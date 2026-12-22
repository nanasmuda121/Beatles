(function () {
  const ROOM_PREFIX = "BTLARC-";
  const ICE_SERVERS = [
    { urls: "stun:stun.l.google.com:19302" },
    { urls: "stun:stun1.l.google.com:19302" },
  ];

  function genCode() {
    const chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    let out = "BTL-";
    for (let i = 0; i < 4; i++) out += chars[Math.floor(Math.random() * chars.length)];
    return out;
  }

  function peerIdFromCode(code) {
    return ROOM_PREFIX + code.trim().toUpperCase().replace(/[^A-Z0-9-]/g, "");
  }

  class P2PRoom {
    constructor() {
      this.peer = null;
      this.isHost = false;
      this.roomCode = null;
      this.gameId = null;
      this.maxUsers = 4;
      this.myPeerId = null;
      this.players = []; // { peerId, id, username, displayName, avatarUrl, isHost, isBot }
      this.conns = new Map(); // host -> map of guest peerId -> DataConnection
      this.hostConn = null; // guest -> DataConnection to host
      this.handlers = {
        onLobby: () => {},
        onStart: () => {},
        onAction: () => {},
        onState: () => {},
        onChat: () => {},
        onError: () => {},
        onClose: () => {},
      };
    }

    setHandlers(h) {
      this.handlers = { ...this.handlers, ...h };
    }

    destroy() {
      try {
        this.conns.forEach((c) => c.close());
        this.conns.clear();
        if (this.hostConn) this.hostConn.close();
        if (this.peer) this.peer.destroy();
      } catch {}
      this.peer = null;
      this.hostConn = null;
      this.roomCode = null;
      this.isHost = false;
      this.players = [];
    }

    create(gameId, maxUsers, me) {
      this.destroy();
      const T = (id, en) => (window.ArcadeI18n ? ArcadeI18n.t(id, en) : id);
      if (typeof Peer === "undefined") {
        this.handlers.onError(T("PeerJS tidak tersedia.", "PeerJS is unavailable."));
        return;
      }
      this.isHost = true;
      this.gameId = gameId;
      this.maxUsers = Math.max(2, Math.min(4, maxUsers || 4));
      this.roomCode = genCode();
      const pid = peerIdFromCode(this.roomCode);

      this.peer = new Peer(pid, {
        debug: 0,
        config: { iceServers: ICE_SERVERS },
      });

      this.peer.on("open", (id) => {
        this.myPeerId = id;
        this.players = [{
          peerId: id,
          id: me.id,
          username: me.username,
          displayName: me.displayName,
          avatarUrl: me.avatarUrl || "",
          isHost: true,
          isBot: false,
        }];
        this._emitLobby();
      });

      this.peer.on("connection", (conn) => {
        this._setupHostGuestConn(conn);
      });

      this.peer.on("error", (err) => {
        if (err.type === "unavailable-id") {
          this.create(gameId, maxUsers, me);
          return;
        }
        this.handlers.onError(`P2P Error: ${err.type || err.message}`);
      });
    }

    join(code, me) {
      this.destroy();
      const T = (id, en) => (window.ArcadeI18n ? ArcadeI18n.t(id, en) : id);
      if (typeof Peer === "undefined") {
        this.handlers.onError(T("PeerJS tidak tersedia.", "PeerJS is unavailable."));
        return;
      }
      const cleanCode = code.trim().toUpperCase();
      if (!cleanCode) {
        this.handlers.onError(T("Masukkan kode room terlebih dahulu.", "Enter a room code first."));
        return;
      }
      this.isHost = false;
      this.roomCode = cleanCode.startsWith("BTL-") ? cleanCode : `BTL-${cleanCode}`;
      const targetId = peerIdFromCode(this.roomCode);

      const guestId = "BTLG-" + Math.random().toString(36).slice(2, 10).toUpperCase() + Date.now().toString(36).toUpperCase();
      this.peer = new Peer(guestId, {
        debug: 0,
        config: { iceServers: ICE_SERVERS },
      });

      this.peer.on("open", (myId) => {
        this.myPeerId = myId;
        const conn = this.peer.connect(targetId, { reliable: true });
        this.hostConn = conn;

        const timeout = setTimeout(() => {
          if (!conn.open) this.handlers.onError("Gagal terhubung ke room (cek kode / jaringan NAT).");
        }, 12000);

        conn.on("open", () => {
          clearTimeout(timeout);
          conn.send({
            t: "hello",
            profile: {
              peerId: myId,
              id: me.id,
              username: me.username,
              displayName: me.displayName,
              avatarUrl: me.avatarUrl || "",
            },
          });
        });

        conn.on("data", (msg) => this._handleGuestMessage(msg));
        conn.on("close", () => {
          this.handlers.onClose("Koneksi ke Host terputus.");
        });
        conn.on("error", (err) => {
          clearTimeout(timeout);
          this.handlers.onError(`Koneksi error: ${err.message || err.type}`);
        });
      });

      this.peer.on("error", (err) => {
        this.handlers.onError(
          err.type === "peer-unavailable"
            ? "Kode room tidak ditemukan atau Host sudah keluar."
            : `P2P Error: ${err.type || err.message}`
        );
      });
    }

    _setupHostGuestConn(conn) {
      conn.on("data", (msg) => {
        if (!msg || typeof msg !== "object") return;
        if (msg.t === "hello") {
          if (this.players.length >= this.maxUsers) {
            conn.send({ t: "full", message: "Room sudah penuh." });
            setTimeout(() => conn.close(), 200);
            return;
          }
          const p = msg.profile || {};
          const safeAv = (window.ArcadeCloud && ArcadeCloud.sanitizeAvatar) ? ArcadeCloud.sanitizeAvatar(p.avatarUrl) : "";
          this.conns.set(conn.peer, conn);
          this.players = this.players.filter((x) => x.peerId !== conn.peer);
          this.players.push({
            peerId: conn.peer,
            id: p.id || null,
            username: p.username || "tamu",
            displayName: (p.displayName || "Pemain").slice(0, 24),
            avatarUrl: safeAv,
            isHost: false,
            isBot: false,
          });
          this.broadcastLobby();
          return;
        }
        if (msg.t === "action") {
          const idx = this.players.findIndex((p) => p.peerId === conn.peer);
          this.handlers.onAction(msg.data, idx, conn.peer);
          return;
        }
        if (msg.t === "chat") {
          const pl = this.players.find((p) => p.peerId === conn.peer);
          const chat = {
            name: pl ? pl.displayName : "Pemain",
            text: String(msg.text || "").slice(0, 120),
          };
          this.broadcast({ t: "chat", chat });
          this.handlers.onChat(chat);
        }
      });

      conn.on("close", () => {
        this.conns.delete(conn.peer);
        this.players = this.players.filter((p) => p.peerId !== conn.peer);
        this.broadcastLobby();
      });
    }

    _handleGuestMessage(msg) {
      if (!msg || typeof msg !== "object") return;
      if (msg.t === "full") {
        this.handlers.onError(msg.message || "Room penuh");
        return;
      }
      if (msg.t === "lobby") {
        this.gameId = msg.gameId;
        this.maxUsers = msg.maxUsers;
        this.players = (msg.players || []).map((p) => ({
          ...p,
          avatarUrl: (window.ArcadeCloud && ArcadeCloud.sanitizeAvatar) ? ArcadeCloud.sanitizeAvatar(p.avatarUrl) : "",
        }));
        this._emitLobby();
        return;
      }
      if (msg.t === "start") {
        this.gameId = msg.gameId;
        this.players = (msg.players || this.players).map((p) => ({
          ...p,
          avatarUrl: (window.ArcadeCloud && ArcadeCloud.sanitizeAvatar) ? ArcadeCloud.sanitizeAvatar(p.avatarUrl) : "",
        }));
        this.handlers.onStart({ gameId: msg.gameId, players: this.players, seed: msg.seed });
        return;
      }
      if (msg.t === "state") {
        this.handlers.onState(msg.state);
        return;
      }
      if (msg.t === "action") {
        this.handlers.onAction(msg.data, msg.fromIndex, msg.fromPeerId);
        return;
      }
      if (msg.t === "chat") {
        this.handlers.onChat(msg.chat);
      }
    }

    _emitLobby() {
      this.handlers.onLobby({
        roomCode: this.roomCode,
        gameId: this.gameId,
        maxUsers: this.maxUsers,
        players: [...this.players],
        isHost: this.isHost,
      });
    }

    broadcast(msg) {
      if (!this.isHost) return;
      this.conns.forEach((c) => {
        if (c.open) c.send(msg);
      });
    }

    broadcastLobby() {
      this._emitLobby();
      this.broadcast({
        t: "lobby",
        gameId: this.gameId,
        maxUsers: this.maxUsers,
        players: this.players,
      });
    }

    startGame(finalPlayers) {
      if (!this.isHost) return;
      this.players = finalPlayers;
      const seed = Math.floor(Math.random() * 1e9);
      this.broadcast({
        t: "start",
        gameId: this.gameId,
        players: this.players,
        seed,
      });
      this.handlers.onStart({ gameId: this.gameId, players: this.players, seed });
    }

    sendAction(data) {
      if (!this.isHost && this.hostConn && this.hostConn.open) {
        this.hostConn.send({ t: "action", data });
      }
    }

    broadcastState(state) {
      if (this.isHost) {
        this.broadcast({ t: "state", state });
      }
    }

    broadcastAction(data, fromIndex = 0) {
      if (this.isHost) {
        this.broadcast({ t: "action", data, fromIndex, fromPeerId: this.myPeerId });
      }
    }

    sendChat(text, myName) {
      const clean = String(text || "").trim().slice(0, 120);
      if (!clean) return;
      if (this.isHost) {
        const chat = { name: myName, text: clean };
        this.broadcast({ t: "chat", chat });
        this.handlers.onChat(chat);
      } else if (this.hostConn && this.hostConn.open) {
        this.hostConn.send({ t: "chat", text: clean });
      }
    }

    updateMyProfile(me) {
      if (this.isHost && this.players.length > 0) {
        this.players[0] = {
          ...this.players[0],
          id: me.id,
          username: me.username,
          displayName: me.displayName,
          avatarUrl: me.avatarUrl || "",
        };
        this.broadcastLobby();
      }
    }

    myPlayerIndex() {
      const idx = this.players.findIndex((p) => p.peerId === this.myPeerId);
      return idx >= 0 ? idx : 0;
    }
  }

  window.ArcadeNet = new P2PRoom();
})();
