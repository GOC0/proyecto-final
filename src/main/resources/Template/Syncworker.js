// ─── syncWorker.js ────────────────────────────────────────────────────────────
// Web Worker: IndexedDB + WebSocket + reconexión con backoff exponencial
// ─────────────────────────────────────────────────────────────────────────────

const DB_NAME    = 'EncuestaDB';
const STORE_NAME = 'registros';
const DB_VERSION = 1;

let db             = null;
let socket         = null;
let reconnectTimer = null;
let reconnectDelay = 3000;
const MAX_DELAY    = 30000;

const WS_URL = `ws://${self.location.host}/ws/sync`;

// ─── Entrada de mensajes ──────────────────────────────────────────────────────
self.onmessage = async e => {
    const { type, data, localId } = e.data;
    switch (type) {
        case 'INIT':       await initDB(); connectWebSocket(); break;
        case 'SAVE':       await saveLocal(data); trySyncPending(); break;
        case 'UPDATE':     await updateLocal(data); break;
        case 'DELETE':     await deleteLocal(localId); break;
        case 'SYNC_NOW':   trySyncPending(); break;
        case 'SYNC_ONE':   await syncOne(localId); break;
        case 'GET_ALL': {
            const records = await getAll();
            self.postMessage({ type: 'ALL_RECORDS', records });
            break;
        }
        case 'DISCONNECT':
            if (socket) socket.close(1000, 'page unload');
            clearTimeout(reconnectTimer);
            break;
    }
};

// ─── IndexedDB ────────────────────────────────────────────────────────────────
function initDB() {
    return new Promise((resolve, reject) => {
        const req = indexedDB.open(DB_NAME, DB_VERSION);

        req.onupgradeneeded = ev => {
            const d = ev.target.result;
            if (!d.objectStoreNames.contains(STORE_NAME)) {
                const store = d.createObjectStore(STORE_NAME, {
                    keyPath: 'localId',
                    autoIncrement: true
                });
                store.createIndex('syncStatus', 'syncStatus', { unique: false });
                store.createIndex('createdAt',  'createdAt',  { unique: false });
            }
        };

        req.onsuccess = ev => {
            db = ev.target.result;
            self.postMessage({ type: 'DB_READY' });
            resolve();
        };

        req.onerror = () => {
            self.postMessage({ type: 'ERROR', message: 'No se pudo abrir la base de datos local.' });
            reject();
        };
    });
}

function saveLocal(data) {
    return new Promise((resolve, reject) => {
        const tx  = db.transaction(STORE_NAME, 'readwrite');
        const req = tx.objectStore(STORE_NAME).add({
            ...data,
            syncStatus: 'pending',
            retries:    0,
            createdAt:  Date.now()
        });
        req.onsuccess = () => { self.postMessage({ type: 'SAVED', localId: req.result }); resolve(); };
        req.onerror   = () => reject(req.error);
    });
}

function updateLocal(data) {
    return new Promise((resolve, reject) => {
        const tx  = db.transaction(STORE_NAME, 'readwrite');
        const req = tx.objectStore(STORE_NAME).put({ ...data, syncStatus: 'pending', updatedAt: Date.now() });
        req.onsuccess = () => { self.postMessage({ type: 'RECORD_UPDATED', localId: data.localId }); resolve(); };
        req.onerror   = () => reject(req.error);
    });
}

function deleteLocal(localId) {
    return new Promise((resolve, reject) => {
        const tx  = db.transaction(STORE_NAME, 'readwrite');
        const req = tx.objectStore(STORE_NAME).delete(localId);
        req.onsuccess = () => { self.postMessage({ type: 'RECORD_DELETED', localId }); resolve(); };
        req.onerror   = () => reject(req.error);
    });
}

function getAll() {
    return new Promise((resolve, reject) => {
        const tx  = db.transaction(STORE_NAME, 'readonly');
        const req = tx.objectStore(STORE_NAME).getAll();
        req.onsuccess = () => resolve(req.result);
        req.onerror   = () => reject(req.error);
    });
}

function markSynced(localId) {
    return new Promise(resolve => {
        const tx    = db.transaction(STORE_NAME, 'readwrite');
        const store = tx.objectStore(STORE_NAME);
        const req   = store.get(localId);
        req.onsuccess = () => {
            const rec = req.result;
            if (rec) { rec.syncStatus = 'synced'; rec.syncedAt = Date.now(); store.put(rec); }
            resolve();
        };
        req.onerror = resolve;
    });
}

function incrementRetry(localId) {
    return new Promise(resolve => {
        const tx    = db.transaction(STORE_NAME, 'readwrite');
        const store = tx.objectStore(STORE_NAME);
        const req   = store.get(localId);
        req.onsuccess = () => {
            const rec = req.result;
            if (rec) { rec.retries = (rec.retries || 0) + 1; store.put(rec); }
            resolve();
        };
        req.onerror = resolve;
    });
}

// ─── WebSocket con backoff exponencial ───────────────────────────────────────
function connectWebSocket() {
    if (socket && (socket.readyState === WebSocket.OPEN || socket.readyState === WebSocket.CONNECTING)) return;

    try { socket = new WebSocket(WS_URL); }
    catch (_) { scheduleReconnect(); return; }

    socket.onopen = () => {
        reconnectDelay = 3000;
        clearTimeout(reconnectTimer);
        self.postMessage({ type: 'WS_STATUS', status: 'connected' });
        trySyncPending();
    };

  worker.onmessage = e => {
      const { type, records, localId } = e.data;
      switch (type) {
          case 'DB_READY':
              worker.postMessage({ type: 'GET_ALL' });
              break;
          case 'SAVED':
              console.log('Guardado local con ID', localId);
              worker.postMessage({ type: 'GET_ALL' }); // refrescar tabla
              break;
          case 'ALL_RECORDS':
              renderTable(records);
              break;
          // ... resto de casos
      }
  };

  function guardarOffline() {
      const data = {
          nombre: document.getElementById('nombre').value,
          apellido: document.getElementById('apellido').value,
          sector: document.getElementById('sector').value,
          telefono: document.getElementById('telefono').value,
          fotoBase64: null
      };
      worker.postMessage({ type: 'SAVE', data });
  }


    socket.onclose = ev => {
        if (ev.code !== 1000) {
            self.postMessage({ type: 'WS_STATUS', status: 'disconnected' });
            scheduleReconnect();
        }
    };

    socket.onerror = () => {
        self.postMessage({ type: 'WS_STATUS', status: 'error' });
    };
}

function scheduleReconnect() {
    clearTimeout(reconnectTimer);
    reconnectTimer = setTimeout(() => {
        connectWebSocket();
        reconnectDelay = Math.min(reconnectDelay * 2, MAX_DELAY);
    }, reconnectDelay);
}

// ─── Sincronización ───────────────────────────────────────────────────────────
async function trySyncPending() {
    if (!socket || socket.readyState !== WebSocket.OPEN) return;
    const records = await getAll();
    const pending = records.filter(r => r.syncStatus === 'pending');
    if (pending.length === 0) return;

    self.postMessage({ type: 'SYNC_STARTED', count: pending.length });

    for (const r of pending) {
        try {
            socket.send(JSON.stringify({ type: 'SYNC', payload: r }));
            await new Promise(res => setTimeout(res, 60));
        } catch (_) {
            await incrementRetry(r.localId);
            self.postMessage({ type: 'ERROR', message: `Error enviando registro ${r.localId}` });
        }
    }
}

async function syncOne(localId) {
    if (!socket || socket.readyState !== WebSocket.OPEN) {
        self.postMessage({ type: 'ERROR', message: 'Sin conexión al servidor.' });
        return;
    }
    const records = await getAll();
    const rec = records.find(r => r.localId === localId);
    if (rec) socket.send(JSON.stringify({ type: 'SYNC', payload: rec }));
}

// ─── Eventos de red ───────────────────────────────────────────────────────────
self.addEventListener('online',  () => { connectWebSocket(); trySyncPending(); });
self.addEventListener('offline', () => {
    self.postMessage({ type: 'WS_STATUS', status: 'disconnected' });
    if (socket) socket.close();
});