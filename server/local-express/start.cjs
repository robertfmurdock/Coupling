const { randomUUID } = require('node:crypto');
const { createServer, ServerResponse, STATUS_CODES } = require('node:http');
const { WebSocket, WebSocketServer } = require('ws');

for (const [name, value] of Object.entries(require('../deploy/config.local.json'))) {
    process.env[name] ??= value;
}

const { createApplication } = require('../build/executable/app.js');
const connections = new Map();
const webSockets = new WebSocketServer({ noServer: true });
const app = createApplication((connectionId, message) => {
    const socket = connections.get(connectionId);
    if (socket?.readyState !== WebSocket.OPEN) return false;
    socket.send(message);
    return true;
});

const http = createServer((request, response) => {
    response.setHeader('X-Coupling-Runner', 'express-local');
    app.http(request, response);
});

const upgrades = createServer();
upgrades.on('upgrade', (request, socket, head) => {
    socket.on('error', () => socket.destroy());
    void upgrade(request, socket, head).catch(error => {
        console.error('Local WebSocket upgrade failed', error);
        reject(socket, 500);
    });
});

function reject(socket, status) {
    if (!socket.destroyed) {
        socket.end(`HTTP/1.1 ${status} ${STATUS_CODES[status]}\r\nConnection: close\r\nContent-Length: 0\r\n\r\n`);
    }
}

async function upgrade(request, socket, head) {
    if (request.url.split('?')[0] !== '/api/websocket') {
        reject(socket, 404);
        return;
    }

    const connectionId = randomUUID();
    request.connectionId = connectionId;
    const status = await authorize(request);
    if (status !== 200) {
        reject(socket, status);
        return;
    }

    let accepted = false;
    try {
        if (!socket.destroyed) {
            webSockets.handleUpgrade(request, socket, head, webSocket => {
                startSession(connectionId, webSocket);
                accepted = true;
            });
        }
    } finally {
        if (!accepted) await app.disconnect(connectionId);
    }
}

function authorize(request) {
    return new Promise(resolve => {
        // Express writes the authorization response here. The upgrade socket
        // is written only by ws or reject(), after authorization completes.
        const response = new ServerResponse(request);
        response.end = () => {
            response.finished = true;
            response.emit('finish');
            resolve(response.statusCode);
            return response;
        };
        app.connect(request, response);
    });
}

function startSession(connectionId, socket) {
    connections.set(connectionId, socket);
    let failed = false;
    const reportFailure = error => {
        failed = true;
        console.error('Local WebSocket session failed', error);
        socket.close();
    };
    let pending = app.notifyConnect(connectionId).catch(reportFailure);
    socket.on('message', data => {
        pending = pending.then(() => {
            if (!failed) return app.message(connectionId, data.toString());
        }).catch(reportFailure);
    });
    socket.on('error', () => socket.close());
    socket.once('close', () => {
        void pending.then(() => {
            connections.delete(connectionId);
            return app.disconnect(connectionId);
        }).catch(error => console.error('Local WebSocket disconnect failed', error));
    });
}

const configuredPort = process.env.PORT;
const port = /^[+-]?\d+$/.test(configuredPort) ? Number(configuredPort) : 3000;
upgrades.listen(3001, () => {
    http.listen(port, () => {
        console.info(JSON.stringify({ message: 'Express server listening', port, env: process.env.NODE_ENV }));
        process.send?.('ready');
    });
});
