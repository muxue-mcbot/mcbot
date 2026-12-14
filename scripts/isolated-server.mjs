// Which isolated validation server a smoke script is pointed at (MC_SERVER_DIR): the game version, read from the loader
// installed in that directory, and what differs between the versions' servers. The game port is checked against the
// version, so a script cannot drive another server by a wrong directory. 1.21.1 NeoForge is runtime/serverbody-validation,
// 1.20.1 Forge is runtime/serverbody-1201 under the same repository root (docs/forge_1201_port.md).
import fs from 'node:fs';
import path from 'node:path';
import { readServerProps } from './rcon.mjs';

const SERVERS = {
  '1.21.1': { gamePort: '25568', activeEffects: 'active_effects' },
  '1.20.1': { gamePort: '25569', activeEffects: 'ActiveEffects' },
};

/** The game version of the server installed in this directory: NeoForge 21.1 is 1.21.1, Forge 1.20.1-* is 1.20.1. */
export function gameVersion(serverDir) {
  const has = (...parts) => fs.existsSync(path.join(serverDir, 'libraries', ...parts));
  if (has('net', 'neoforged', 'neoforge') && fs.readdirSync(path.join(serverDir, 'libraries', 'net', 'neoforged', 'neoforge')).some(v => v.startsWith('21.1.'))) return '1.21.1';
  if (has('net', 'minecraftforge', 'forge') && fs.readdirSync(path.join(serverDir, 'libraries', 'net', 'minecraftforge', 'forge')).some(v => v.startsWith('1.20.1-'))) return '1.20.1';
  throw new Error(`No supported server installed in ${serverDir}`);
}

/**
 * The isolated server in serverDir: its server.properties, game version, game port (a number, for test players) and the
 * NBT key of a living entity's effects. Throws when the port is not that version's isolated server port.
 */
export function isolatedServer(serverDir) {
  const props = readServerProps(serverDir);
  const version = gameVersion(serverDir);
  const server = SERVERS[version];
  if (props['server-port'] !== server.gamePort) throw new Error(`${serverDir} runs ${version} on port ${props['server-port']}, not the isolated ${server.gamePort}`);
  return { props, version, gamePort: Number(server.gamePort), activeEffects: server.activeEffects };
}
