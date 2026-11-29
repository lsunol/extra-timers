#!/usr/bin/env node
// Genera las definiciones de agentes de cada harness a partir de los originales
// portables en .agents/agents/*.md. Sin dependencias. Uso: node scripts/sync-agents.mjs
//
// Frontmatter portable admitido en los originales:
//   name:        identificador (kebab-case)
//   description: cuándo usar el agente (una línea)
//   access:      read-only | run | docs | write
//                run = lectura + bash (QA en emulador, tests) sin editar código
//                docs = lectura + escritura de documentación (sin bash)
//   model:       provider/modelo explícito para pi/opencode (obligatorio)
//   claude-model: alias de Claude Code (haiku|sonnet|opus). Por defecto: haiku
//   copilot-model: modelo de GitHub Copilot. Por defecto: gpt-6-luna
//   thinking:    off | minimal | low | medium | high | xhigh
//   skills:      lista CSV de skills ya instaladas. Se propaga al frontmatter de pi y, en
//                todos los harnesses, a una sección «Skills asignadas» con la ruta del
//                SKILL.md (proyecto: .agents/skills/; global: ~/.agents/skills/).
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const srcDir = path.join(root, ".agents", "agents");

const TOOLS = {
  claude: {
    "read-only": "Read, Grep, Glob, WebSearch, WebFetch",
    docs: "Read, Grep, Glob, WebSearch, WebFetch, Write, Edit",
    run: "Read, Grep, Glob, Bash",
    write: "Read, Grep, Glob, WebSearch, WebFetch, Write, Edit, Bash",
  },
  // web_search/fetch_content/get_search_content: pi-web-access, cargado en los hijos vía
  // subagents.defaultSubagentOnlyExtensions (settings de usuario).
  pi: {
    "read-only": "read, grep, find, ls, web_search, fetch_content, get_search_content",
    docs: "read, grep, find, ls, write, edit, web_search, fetch_content, get_search_content",
    run: "read, grep, find, ls, bash",
    write: "read, grep, find, ls, write, edit, bash, web_search, fetch_content, get_search_content",
  },
  copilot: {
    "read-only": ["read", "search", "web"],
    docs: ["read", "search", "web", "edit"],
    run: ["read", "search", "execute"],
    write: ["read", "search", "web", "edit", "execute"],
  },
  opencode: {
    "read-only": { write: false, edit: false, bash: false },
    docs: { write: true, edit: true, bash: false },
    run: { write: false, edit: false, bash: true },
    write: { write: true, edit: true, bash: true },
  },
};

function parse(file) {
  const raw = fs.readFileSync(file, "utf8").replace(/\r\n/g, "\n");
  const m = raw.match(/^---\n([\s\S]*?)\n---\n?([\s\S]*)$/);
  if (!m) throw new Error(`${file}: falta el frontmatter`);
  const meta = {};
  for (const line of m[1].split("\n")) {
    const kv = line.match(/^([\w-]+):\s*(.*)$/);
    if (kv) meta[kv[1]] = kv[2].trim();
  }
  for (const k of ["name", "description", "access", "model", "thinking"]) {
    if (!meta[k]) throw new Error(`${file}: falta '${k}' en el frontmatter`);
  }
  if (!TOOLS.claude[meta.access]) throw new Error(`${file}: access inválido '${meta.access}'`);
  return { meta, body: m[2].trimStart() };
}

const q = (s) => JSON.stringify(s); // YAML acepta cadenas JSON

// Ruta portable del SKILL.md: primero la del proyecto, luego la global (~/.agents/skills).
const missingSkills = new Set();
function skillPath(name) {
  if (fs.existsSync(path.join(root, ".agents", "skills", name, "SKILL.md"))) return `.agents/skills/${name}/SKILL.md`;
  if (!fs.existsSync(path.join(os.homedir(), ".agents", "skills", name, "SKILL.md"))) missingSkills.add(name);
  return `~/.agents/skills/${name}/SKILL.md`;
}
function skillsSection(skills) {
  const list = (skills || "").split(",").map((s) => s.trim()).filter(Boolean);
  if (!list.length) return "";
  return "\n\n## Skills asignadas\n\n" +
    "Lee el `SKILL.md` (y solo las referencias que necesites) cuando la tarea coincida con su uso; " +
    "si tu harness ya las expone como skills, usa ese mecanismo. Rutas del proyecto desde la raíz " +
    "del repo; globales en `~/.agents/skills/` (ver AGENTS.md).\n\n" +
    list.map((s) => `- \`${s}\` — \`${skillPath(s)}\``).join("\n") + "\n";
}
const claudeModel = (meta) => meta["claude-model"] || "haiku";
const copilotModel = (meta) => meta["copilot-model"] || (meta.model.startsWith("github-copilot/") ? meta.model.slice(15) : "gpt-6-luna");
const HEADER = "<!-- GENERADO por scripts/sync-agents.mjs desde .agents/agents/. No editar. -->\n\n";

const targets = [
  {
    dir: ".claude/agents",
    file: (n) => `${n}.md`,
    fm: (meta) =>
      `name: ${meta.name}\ndescription: ${q(meta.description)}\ntools: ${TOOLS.claude[meta.access]}\nmodel: ${claudeModel(meta)}`,
  },
  {
    dir: ".pi/agents",
    file: (n) => `${n}.md`,
    fm: ({ name, description, access, model, thinking, skills }) =>
      `name: ${name}\ndescription: ${q(description)}\ntools: ${TOOLS.pi[access]}\nmodel: ${model}\nthinking: ${thinking}` +
      (skills ? `\nskills: ${skills}` : "") +
      `\ninheritProjectContext: true\ninheritSkills: true`,
  },
  {
    dir: ".opencode/agent",
    file: (n) => `${n}.md`,
    fm: ({ description, access, model }) =>
      `description: ${q(description)}\nmode: subagent\nmodel: ${model}\ntools:\n` + 
      Object.entries(TOOLS.opencode[access]).map(([k, v]) => `  ${k}: ${v}`).join("\n"),
  },
  {
    dir: ".github/agents",
    file: (n) => `${n}.agent.md`,
    fm: (meta) =>
      `name: ${meta.name}\ndescription: ${q(meta.description)}\ntools: ${q(TOOLS.copilot[meta.access])}\nmodel: ${copilotModel(meta)}`,
  },
];

const sources = fs.readdirSync(srcDir).filter((f) => f.endsWith(".md")).sort();
const agents = sources.map((f) => parse(path.join(srcDir, f)));
for (const a of agents) a.body = a.body.trimEnd() + skillsSection(a.meta.skills) + (a.meta.skills ? "" : "\n");

for (const t of targets) {
  const dir = path.join(root, t.dir);
  fs.mkdirSync(dir, { recursive: true });
  const expected = new Set(agents.map((a) => t.file(a.meta.name)));
  // Borra copias generadas de agentes que ya no existen (solo las que llevan la cabecera).
  for (const f of fs.readdirSync(dir)) {
    const p = path.join(dir, f);
    if (!expected.has(f) && fs.readFileSync(p, "utf8").includes("GENERADO por scripts/sync-agents.mjs")) {
      fs.unlinkSync(p);
    }
  }
  for (const a of agents) {
    fs.writeFileSync(path.join(dir, t.file(a.meta.name)), `---\n${t.fm(a.meta)}\n---\n${HEADER}${a.body}`);
  }
  console.log(`${t.dir}: ${agents.length} agentes`);
}
if (missingSkills.size) {
  console.warn(`AVISO: skills no instaladas en esta máquina: ${[...missingSkills].join(", ")} (ver docs/development/skills.md)`);
}

// ---------------------------------------------------------------------------
// Comandos (prompt templates) portables: .agents/commands/<nombre>.md
// Frontmatter: description (obligatorio), argument-hint (opcional).
// Cuerpo con $1, $2… y $ARGUMENTS (pi, Claude Code y opencode los entienden;
// para Copilot se traducen a ${input:...}).
const cmdDir = path.join(root, ".agents", "commands");
if (fs.existsSync(cmdDir)) {
  const CMD_HEADER = "<!-- GENERADO por scripts/sync-agents.mjs desde .agents/commands/. No editar. -->\n\n";
  const cmds = fs.readdirSync(cmdDir).filter((f) => f.endsWith(".md")).sort().map((f) => {
    const raw = fs.readFileSync(path.join(cmdDir, f), "utf8").replace(/\r\n/g, "\n");
    const m = raw.match(/^---\n([\s\S]*?)\n---\n?([\s\S]*)$/);
    if (!m) throw new Error(`${f}: falta el frontmatter`);
    const meta = {};
    for (const line of m[1].split("\n")) {
      const kv = line.match(/^([\w-]+):\s*(.*)$/);
      if (kv) meta[kv[1]] = kv[2].trim().replace(/^"(.*)"$/, "$1");
    }
    if (!meta.description) throw new Error(`${f}: falta 'description'`);
    return { name: f.replace(/\.md$/, ""), meta, body: m[2].trimStart() };
  });
  const hint = (meta) => (meta["argument-hint"] ? `\nargument-hint: ${q(meta["argument-hint"])}` : "");
  const cmdTargets = [
    { dir: ".pi/prompts", file: (n) => `${n}.md`, fm: (meta) => `description: ${q(meta.description)}${hint(meta)}`, body: (b) => b },
    { dir: ".claude/commands", file: (n) => `${n}.md`, fm: (meta) => `description: ${q(meta.description)}${hint(meta)}`, body: (b) => b },
    { dir: ".opencode/command", file: (n) => `${n}.md`, fm: (meta) => `description: ${q(meta.description)}`, body: (b) => b },
    {
      dir: ".github/prompts",
      file: (n) => `${n}.prompt.md`,
      fm: (meta) => `description: ${q(meta.description)}\nmode: agent`,
      body: (b) => b.replace(/\$ARGUMENTS/g, "${input:arguments}").replace(/\$(\d)/g, "${input:arg$1}"),
    },
  ];
  for (const t of cmdTargets) {
    const dir = path.join(root, t.dir);
    fs.mkdirSync(dir, { recursive: true });
    const expected = new Set(cmds.map((c) => t.file(c.name)));
    for (const f of fs.readdirSync(dir)) {
      const p = path.join(dir, f);
      if (!expected.has(f) && fs.readFileSync(p, "utf8").includes("GENERADO por scripts/sync-agents.mjs desde .agents/commands")) fs.unlinkSync(p);
    }
    for (const c of cmds) fs.writeFileSync(path.join(dir, t.file(c.name)), `---\n${t.fm(c.meta)}\n---\n${CMD_HEADER}${t.body(c.body)}`);
    console.log(`${t.dir}: ${cmds.length} comandos`);
  }
}
