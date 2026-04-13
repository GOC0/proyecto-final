/**
 * syncWorker.js — Web Worker
 * Responsabilidades:
 *  1. Guardar formularios en IndexedDB (almacenamiento local)
 *  2. Conectarse al servidor por WebSocket
 *  3. Sincronizar los registros pendientes cuando haya conexión
 */

const DB_NAME    = 'encuestaDB';
const DB_VERSION = 1;
const STORE_NAME = 'formularios';
const WS_URL     = 'ws://localhost:8080/ws/sync'; // ← ajustar al servidor real

let db  = null;
let ws  = null;
let reconnectTimer = null;

function openDB() {
    return new Promise((resolve, reject) => {
        const req = indexedDB.open(DB_NAME, DB_VERSION);

        req.onupgradeneeded = e => {
            const database = e.target.result;
            if (!database.objectStoreNames.contains(STORE_NAME)) {
                const store = database.createObjectStore(STORE_NAME, {
                    keyPath: 'localId',
                    autoIncrement: true
                });
                store.createIndex('syncStatus', 'syncStatus', { unique: false });
            }
        };

        req.onsuccess = e => resolve(e.target.result);
        req.onerror   = e => reject(e.target.error);
    });
}

function saveFormulario(data) {
    return new Promise((resolve, reject) => {
        const tx    = db.transaction(STORE_NAME, 'readwrite');
        const store = tx.objectStore(STORE_NAME);
        const record = { ...data, syncStatus: 'pending', createdAt: Date.now() };
        const req  = store.add(record);
        req.onsuccess = () => resolve(req.result);   // devuelve localId
        req.onerror   = () => reject(req.error);
    });
}

function getPendingRecords() {
    return new Promise((resolve, reject) => {
        const tx    = db.transaction(STORE_NAME, 'readonly');
        const store = tx.objectStore(STORE_NAME);
        const index = store.index('syncStatus');
        const req   = index.getAll('pending');
        req.onsuccess = () => resolve(req.result);
        req.onerror   = () => reject(req.error);
    });
}

function markAsSynced(localId) {
    return new Promise((resolve, reject) => {
        const tx    = db.transaction(STORE_NAME, 'readwrite');
        const store = tx.objectStore(STORE_NAME);
        const req   = store.get(localId);
        req.onsuccess = () => {
            const record = req.result;
            if (record) {
                record.syncStatus = 'synced';
                record.syncedAt   = Date.now();
                store.put(record).onsuccess = resolve;
            } else {
                resolve();
            }
        };
        req.onerror = () => reject(req.error);
    });
}

function getAllRecords() {
    return new Promise((resolve, reject) => {
        const tx    = db.transaction(STORE_NAME, 'readonly');
        const store = tx.objectStore(STORE_NAME);
        const req   = store.getAll();
        req.onsuccess = () => resolve(req.result);
        req.onerror   = () => reject(req.error);
    });
}

function connectWebSocket() {
    if (ws && (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING)) return;

    ws = new WebSocket(WS_URL);

    ws.onopen = () => {
        clearTimeout(reconnectTimer);
        postMessage({ type: 'WS_STATUS', status: 'connected' });
        syncPending(); // intentar sincronizar al conectar
    };

    ws.onmessage = async e => {
        try {
            const msg = JSON.parse(e.data);

            // El servidor confirma que recibió un registro
            if (msg.type === 'ACK' && msg.localId != null) {
                await markAsSynced(msg.localId);
                postMessage({ type: 'SYNC_ACK', localId: msg.localId });
            }
        } catch (err) {
            console.error('[Worker] Error procesando mensaje WS:', err);
        }
    };

    ws.onerror = () => {
        postMessage({ type: 'WS_STATUS', status: 'error' });
    };

    ws.onclose = () => {
        postMessage({ type: 'WS_STATUS', status: 'disconnected' });
        reconnectTimer = setTimeout(connectWebSocket, 10_000);
    };
}

async function syncPending() {
    if (!ws || ws.readyState !== WebSocket.OPEN) return;

    const pending = await getPendingRecords();
    for (const record of pending) {
        ws.send(JSON.stringify({ type: 'SYNC', payload: record }));
    }

    postMessage({ type: 'SYNC_STARTED', count: pending.length });
}

self.onmessage = async e => {
    const { type, data } = e.data;

    switch (type) {

        case 'INIT': {
            try {
                db = await openDB();
                postMessage({ type: 'DB_READY' });
                connectWebSocket();
            } catch (err) {
                postMessage({ type: 'ERROR', message: 'Error abriendo IndexedDB: ' + err.message });
            }
            break;
        }

        case 'SAVE': {
            try {
                const localId = await saveFormulario(data);
                postMessage({ type: 'SAVED', localId });

                syncPending();
            } catch (err) {
                postMessage({ type: 'ERROR', message: 'Error guardando: ' + err.message });
            }
            break;
        }

        case 'SYNC_NOW': {
            syncPending();
            break;
        }

        case 'GET_ALL': {
            try {
                const records = await getAllRecords();
                postMessage({ type: 'ALL_RECORDS', records });
            } catch (err) {
                postMessage({ type: 'ERROR', message: 'Error obteniendo registros: ' + err.message });
            }
            break;
        }

        case 'DISCONNECT': {
            if (ws) ws.close();
            clearTimeout(reconnectTimer);
            break;
        }
    }
};