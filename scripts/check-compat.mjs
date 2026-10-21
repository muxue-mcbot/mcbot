#!/usr/bin/env node
// 核对 compat.json 和各模组代码里锁的版本是否一致：平台版本、jar 名、被适配模组的 mod id 和确切版本。还核对版本号（主程序和核心同版本、插件的 coreMin）。
// 还核对每个附属模组登记的 id：命名空间必须是它 requires 里的 mod id（运行端的「给 AI 用」开关按这个对应关系过滤）。
// 用法：node scripts/check-compat.mjs [compat.json]；有不一致时列出来并以 1 退出。
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { parseVersion, compareVersions } from './version.mjs';

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');

export function loadCompat(file = path.join(root, 'compat.json')) {
  return JSON.parse(fs.readFileSync(file, 'utf8'));
}

function javaSources(dir) {
  const out = [];
  const walk = d => {
    for (const entry of fs.readdirSync(d, { withFileTypes: true })) {
      const p = path.join(d, entry.name);
      if (entry.isDirectory()) walk(p);
      else if (entry.name.endsWith('.java')) out.push(fs.readFileSync(p, 'utf8'));
    }
  };
  if (fs.existsSync(dir)) walk(dir);
  return out.join('\n');
}

export function gradleProperty(project, key) {
  const file = path.join(root, project, 'gradle.properties');
  if (!fs.existsSync(file)) return undefined;
  const line = fs.readFileSync(file, 'utf8').split(/\r?\n/).find(l => l.startsWith(`${key}=`));
  return line?.slice(key.length + 1).trim();
}

function jarName(project) {
  const name = path.basename(project);
  const version = gradleProperty(project, 'mod_version');
  return version ? `${name}-${version}.jar` : undefined;
}

/**
 * 附属模组源码里登记给 MCBOT 的 id：id() 返回的字面量或常量、带 String id 参数的 record 构造时传的字面量、registerHint 的第一个参数。
 * 认不出来的写法放进 unresolved，宁可报错也不让对应关系悄悄失效。
 */
export function registeredIds(sources) {
  const ids = [], unresolved = [];
  for (const m of sources.matchAll(/\bString\s+id\s*\(\s*\)\s*\{\s*return\s+([^;]+?)\s*;/g)) {
    const expr = m[1];
    if (/^"[^"]*"$/.test(expr)) ids.push(expr.slice(1, -1));
    else if (/^[A-Z][A-Z0-9_]*$/.test(expr)) {
      const c = new RegExp(`\\b${expr}\\s*=\\s*"([^"]+)"`).exec(sources);
      if (c) ids.push(c[1]); else unresolved.push(expr);
    } else unresolved.push(expr);
  }
  for (const m of sources.matchAll(/\brecord\s+(\w+)\s*\(\s*String\s+id\b/g)) {
    for (const n of sources.matchAll(new RegExp(`\\bnew\\s+${m[1]}\\s*\\(\\s*([^,)]+)`, 'g'))) {
      if (/^"[^"]*"$/.test(n[1].trim())) ids.push(n[1].trim().slice(1, -1)); else unresolved.push(n[1].trim());
    }
  }
  for (const m of sources.matchAll(/\bregisterHint\s*\(\s*([^,)]+)/g)) {
    if (/^"[^"]*"$/.test(m[1].trim())) ids.push(m[1].trim().slice(1, -1)); else unresolved.push(m[1].trim());
  }
  return { ids: [...new Set(ids)], unresolved };
}

const validVersion = (v) => { try { parseVersion(v); return true; } catch { return false; } };

/**
 * 版本号（set-version.mjs 改的那几处）：主程序和核心同一个版本（运行端 package.json 和 lock、核心 mod_version）；
 * 每个插件的 coreMin 不高于核心版本，和它 gradle.properties 的 core_min 一致；mods.toml 里对核心的要求用 core_min，
 * build.gradle 里核心的 jar 名跟着核心的 mod_version 走，不写死。
 */
function checkVersions(compat, coreVersion) {
  const problems = [];
  if (!validVersion(coreVersion)) return [`核心的 mod_version 不是 0.0.1 这样的版本号：${coreVersion}`];
  const pkg = JSON.parse(fs.readFileSync(path.join(root, 'client-runtime', 'package.json'), 'utf8'));
  const lock = JSON.parse(fs.readFileSync(path.join(root, 'client-runtime', 'package-lock.json'), 'utf8'));
  for (const [where, v] of [['client-runtime/package.json', pkg.version], ['client-runtime/package-lock.json', lock.version], ['client-runtime/package-lock.json 的 packages[""]', lock.packages?.['']?.version]]) {
    if (v !== coreVersion) problems.push(`主程序版本：${where} 是 ${v}，核心 mod_version 是 ${coreVersion}（两者应相同，用 set-version.mjs app 改）`);
  }
  for (const adapter of compat.adapters.filter((a) => a.kind === 'addon')) {
    const version = gradleProperty(adapter.project, 'mod_version');
    if (!validVersion(version)) problems.push(`${adapter.id}：mod_version 不是 0.0.1 这样的版本号：${version}`);
    if (!validVersion(adapter.coreMin)) { problems.push(`${adapter.id}：缺 coreMin 或格式不对：${adapter.coreMin}`); continue; }
    if (compareVersions(adapter.coreMin, coreVersion) > 0) problems.push(`${adapter.id}：coreMin ${adapter.coreMin} 比核心 ${coreVersion} 还新`);
    const coreMin = gradleProperty(adapter.project, 'core_min');
    if (coreMin !== adapter.coreMin) problems.push(`${adapter.id}：gradle.properties 的 core_min 是 ${coreMin}，清单 coreMin 是 ${adapter.coreMin}`);
    const toml = fs.readFileSync(path.join(root, adapter.project, 'src/main/templates/META-INF/neoforge.mods.toml'), 'utf8');
    const range = new RegExp(`modId="${compat.core.id}"\\s*type="required"\\s*versionRange="([^"]*)"`).exec(toml)?.[1];
    if (range !== '[${core_min},)') problems.push(`${adapter.id}：neoforge.mods.toml 对核心的要求是 ${range}，应写成 [\${core_min},)`);
    const gradle = fs.readFileSync(path.join(root, adapter.project, 'build.gradle'), 'utf8');
    if (/mcbot-server-control-\d/.test(gradle) || !gradle.includes('coreProps.mod_version')) problems.push(`${adapter.id}：build.gradle 里核心的 jar 名要按核心 gradle.properties 的 mod_version 拼，不能写死`);
  }
  return problems;
}

export function checkCompat(compat) {
  const problems = [];
  const core = compat.core;
  // The 1.21.1 NeoForge build is the one this list describes (the 1.20.1 Forge build has its own TargetPlatform).
  const api = javaSources(path.join(root, core.project, 'src/neoforge-1.21.1/java/com/mcbot/servercontrol/api'));
  const pinned = /MINECRAFT\s*=\s*"([^"]+)"\s*,\s*LOADER\s*=\s*"([^"]+)"\s*,\s*LOADER_MIN\s*=\s*"([^"]+)"/.exec(api);
  if (!pinned) problems.push('TargetPlatform 里找不到 MINECRAFT / LOADER / LOADER_MIN');
  else {
    if (pinned[1] !== compat.platform.minecraft) problems.push(`Minecraft：清单 ${compat.platform.minecraft}，TargetPlatform ${pinned[1]}`);
    if (pinned[2] !== compat.platform.loader) problems.push(`加载器：清单 ${compat.platform.loader}，TargetPlatform ${pinned[2]}`);
    if (pinned[3] !== compat.platform.loaderMin) problems.push(`NeoForge 最低版本：清单 ${compat.platform.loaderMin}，TargetPlatform ${pinned[3]}`);
  }
  for (const project of [core.project, ...compat.adapters.filter(a => a.kind === 'addon').map(a => a.project)]) {
    const range = /modId="neoforge"[\s\S]*?versionRange="\[([^,\]]+),\)"/.exec(fs.readFileSync(path.join(root, project, 'src/main/templates/META-INF/neoforge.mods.toml'), 'utf8'));
    if (range?.[1] !== compat.platform.loaderMin) problems.push(`${project}：neoforge.mods.toml 的 NeoForge 下限是 ${range?.[1]}，清单 ${compat.platform.loaderMin}`);
  }
  if (jarName(core.project) !== core.jar) problems.push(`核心 jar：清单 ${core.jar}，构建出来是 ${jarName(core.project)}`);
  problems.push(...checkVersions(compat, gradleProperty(core.project, 'mod_version')));
  const ids = new Set();
  for (const adapter of compat.adapters) {
    if (ids.has(adapter.id)) problems.push(`适配 id 重复：${adapter.id}`);
    ids.add(adapter.id);
    if (!['addon', 'config'].includes(adapter.kind)) problems.push(`${adapter.id}：未知的 kind ${adapter.kind}`);
    if (adapter.kind === 'addon' && jarName(adapter.project) !== adapter.jar) problems.push(`${adapter.id}：清单 jar ${adapter.jar}，构建出来是 ${jarName(adapter.project)}`);
    const sources = adapter.project ? javaSources(path.join(root, adapter.project, 'src/main/java')) : '';
    for (const need of adapter.requires ?? []) {
      if (need.ref) {
        if (!compat.adapters.some(a => a.id === need.ref)) problems.push(`${adapter.id}：引用了不存在的适配 ${need.ref}`);
        continue;
      }
      if (!sources.includes(`"${need.modId}"`)) problems.push(`${adapter.id}：代码里没有 mod id "${need.modId}"`);
      if (!sources.includes(`"${need.version}"`)) problems.push(`${adapter.id}：代码里没有锁 ${need.modId} 的版本 "${need.version}"`);
      const m = need.modrinth;
      if (!m || !/^https:\/\/cdn\.modrinth\.com\//.test(m.url ?? '') || !m.file || !(m.size > 0)) problems.push(`${adapter.id}：${need.modId} 缺官方下载信息（Modrinth 的 url、文件名、大小）`);
    }
    if (adapter.kind === 'addon') {
      // 运行端按命名空间把 hello 里的条目对应到插件（「给 AI 用」开关、插件说明），所以登记的 id 必须在 requires 的 mod id 下
      const modIds = (adapter.requires ?? []).filter(r => r.modId).map(r => r.modId);
      const { ids: registered, unresolved } = registeredIds(sources);
      for (const expr of unresolved) problems.push(`${adapter.id}：无法从源码确定登记的 id（${expr}），请改用字面量或常量`);
      if (!registered.length && !unresolved.length) problems.push(`${adapter.id}：源码里没有找到登记给 MCBOT 的 id`);
      for (const id of registered) {
        const ns = id.includes(':') ? id.slice(0, id.indexOf(':')) : '';
        if (!modIds.includes(ns)) problems.push(`${adapter.id}：登记的 id ${id} 的命名空间不是 requires 中的 mod id（${modIds.join('、')}）`);
      }
    }
    if (adapter.kind === 'config') {
      for (const [mod, version] of Object.entries(adapter.config?.mods ?? {})) {
        const target = compat.adapters.flatMap(a => a.requires ?? []).find(r => r.modId === mod);
        if (!target) problems.push(`${adapter.id}：配置开启的 ${mod} 在清单里没有下载信息`);
        else if (target.version !== version) problems.push(`${adapter.id}：配置写 ${mod} ${version}，清单下载的是 ${target.version}`);
      }
    }
  }
  return problems;
}

if (process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const compat = loadCompat(process.argv[2] ? path.resolve(process.argv[2]) : undefined);
  const problems = checkCompat(compat);
  if (problems.length) {
    console.error(`compat.json 和代码对不上（${problems.length} 处）：`);
    for (const p of problems) console.error(`- ${p}`);
    process.exit(1);
  }
  console.log(`compat.json 和代码一致：MC ${compat.platform.minecraft}，NeoForge ${compat.platform.loaderMin} 及以上，${compat.adapters.length} 个适配`);
}
