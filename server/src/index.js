import { createApp } from './app.js';

const port = Number(process.env.PORT ?? 3000);
const minPlayers = Number(process.env.MIN_PLAYERS ?? 6);
const allowBots = (process.env.ALLOW_BOTS ?? 'true') !== 'false';

const { server, close } = createApp({ minPlayers, allowBots });

server.listen(port, () => {
  console.log(`Loup-Garou server prêt sur :${port} (minPlayers=${minPlayers}, bots=${allowBots})`);
});

const shutdown = () => close().then(() => process.exit(0));
process.on('SIGTERM', shutdown);
process.on('SIGINT', shutdown);
