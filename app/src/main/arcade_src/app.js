(function () {
  const GAME_ORDER = ["chess", "ludo", "pool", "snakes", "music_match", "connect4"];
  const PLAYER_COLORS = ["#ef4444", "#22c55e", "#eab308", "#3b82f6"];
  const BOT_NAMES = ["Bot Lennon", "Bot McCartney", "Bot Harrison", "Bot Starr"];
  const T = (id, en) => (window.ArcadeI18n ? ArcadeI18n.t(id, en) : id);

  const STATIC_TEXT = {
    brandSub: ["2–4 Pemain • PeerJS P2P", "2–4 Players • PeerJS P2P"],
    heroTitle: ["Beatles Arcade — 6 Game Pilihan", "Beatles Arcade — 6 Classic Games"],
    heroDesc: [
      "Mainkan Catur (gaya Chess.com), Ludo klasik, 8-Ball Pool (kontrol stik), Ular Tangga, Music Match, dan Empat Sekaris. Nama & foto profil tersinkron otomatis dari akun Cloud-mu!",
      "Play Chess (Chess.com style), classic Ludo, 8-Ball Pool (stick controls), Snakes & Ladders, Music Match, and Connect-4. Your Cloud name & avatar sync automatically!",
    ],
    syncCloudBtn: ["☁️ Profil Cloud", "☁️ Cloud Profile"],
    joinRoomBtn: ["🔗 Gabung Room P2P", "🔗 Join P2P Room"],
    filterAll: ["Semua (6)", "All (6)"],
    filterSingle: ["Single Player", "Single Player"],
    filterMulti: ["Multiplayer (2–4P)", "Multiplayer (2–4P)"],
    backLobby: ["← Lobby", "← Lobby"],
    copyCode: ["📋 Salin Kode", "📋 Copy Code"],
    restartBtn: ["↻ Ulang", "↻ Restart"],
    sideInfoTitle: ["Info & Log Permainan", "Game Info & Log"],
    chatTitle: ["Chat Room P2P", "P2P Room Chat"],
    sendBtn: ["Kirim", "Send"],
    cloudTitle: ["☁️ Profil Beatles Cloud", "☁️ Beatles Cloud Profile"],
    cloudDesc: [
      "Nama dan foto profil otomatis disinkronkan dari akun Beatles Cloud yang sedang login di aplikasi.",
      "Your name and avatar are automatically synced from your logged-in Beatles Cloud account.",
    ],
    cloudRefreshBtn: ["↻ Sinkron Ulang Profil Cloud", "↻ Refresh Cloud Profile"],
    guestLabel: ["Atau pakai nama tamu lokal (jika belum login)", "Or set a local guest name (when signed out)"],
    saveBtn: ["Simpan", "Save"],
  };

  function applyStaticI18n() {
    document.querySelectorAll("[data-i18n]").forEach((el) => {
      const pair = STATIC_TEXT[el.dataset.i18n];
      if (pair) el.textContent = T(pair[0], pair[1]);
    });
    const lt = $("btnLangToggle");
    if (lt) lt.textContent = (window.ArcadeI18n && ArcadeI18n.isEn()) ? "EN" : "ID";
    const chatInp = $("chatInput");
    if (chatInp) chatInp.placeholder = T("Kirim pesan...", "Send message...");
    const guestInp = $("guestNameInput");
    if (guestInp) guestInp.placeholder = T("Nama tampilan...", "Display name...");
    const lmSolo = $("launchModeSolo"); if (lmSolo) lmSolo.textContent = T("🤖 Single Player", "🤖 Single Player");
    const lmLoc = $("launchModeLocal"); if (lmLoc) lmLoc.textContent = T("📱 Lokal (1 HP)", "📱 Local (1 Phone)");
    const lmP2P = $("launchModeP2P"); if (lmP2P) lmP2P.textContent = T("🌐 Room P2P", "🌐 P2P Room");
    const lStart = $("launchStartBtn"); if (lStart) lStart.textContent = T("▶ Mulai Sekarang", "▶ Start Now");
    const rCreate = $("roomCreateBtn"); if (rCreate) rCreate.textContent = T("✨ Buat Room Baru", "✨ Create New Room");
    const rJoin = $("roomJoinBtn"); if (rJoin) rJoin.textContent = T("Gabung", "Join");
    const rCopy = $("roomCopyBtn"); if (rCopy) rCopy.textContent = T("📋 Salin Kode", "📋 Copy Code");
    const rStart = $("roomStartGameBtn"); if (rStart) rStart.textContent = T("▶ Mulai Game", "▶ Start Game");
    const rLeave = $("roomLeaveBtn"); if (rLeave) rLeave.textContent = T("Keluar", "Leave");
    document.querySelectorAll("[data-diff]").forEach((b) => {
      const d = b.dataset.diff;
      b.textContent = d === "easy" ? T("Santai", "Easy") : d === "hard" ? T("Sulit", "Hard") : T("Menengah", "Medium");
    });
    const p = ArcadeCloud.getProfile();
    renderTopProfile(p);
    renderLobby();
  }

  const $ = (id) => document.getElementById(id);

  let currentFilter = "all";
  let activeGameHandle = null;
  let activeCtx = null;
  let launchCfg = { gameId: "chess", mode: "solo", count: 2, difficulty: "medium" };
  let toastTimer = null;

  function toast(msg) {
    const el = $("toast");
    el.textContent = msg;
    el.classList.remove("hidden");
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.add("hidden"), 2600);
  }

  function escapeHtml(s) {
    return String(s || "").replace(/[&<>"']/g, (m) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[m]));
  }

  function safeImg(u) {
    if (window.ArcadeCloud && ArcadeCloud.sanitizeAvatar) return ArcadeCloud.sanitizeAvatar(u);
    return /^data:image\/(jpeg|jpg|png|webp);base64,[A-Za-z0-9+/=]+$/.test(String(u || "")) ? u : "";
  }

  function makeAvatarHtml(player, cls = "") {
    const initial = escapeHtml((player.displayName || "P")[0].toUpperCase());
    const av = safeImg(player.avatarUrl);
    if (av) {
      return `<span class="avatar ${cls}"><img src="${escapeHtml(av)}" alt="" onerror="this.remove();this.parentNode.textContent='${initial}'" /></span>`;
    }
    return `<span class="avatar ${cls}">${initial}</span>`;
  }

  function renderTopProfile(p) {
    $("topName").textContent = p.displayName;
    $("topHandle").textContent = p.source === "cloud" ? `@${p.username} • Cloud` : "Tamu • Ketuk kelola";
    const av = safeImg(p.avatarUrl);
    $("topAvatar").innerHTML = av
      ? `<img src="${escapeHtml(av)}" alt="" onerror="this.remove();this.parentNode.textContent='${escapeHtml((p.displayName || "P")[0].toUpperCase())}'" />`
      : escapeHtml((p.displayName || "P")[0].toUpperCase());
    const card = $("cloudNativeCard");
    if (card) {
      card.innerHTML = `
        ${makeAvatarHtml(p)}
        <div class="cloud-item-meta">
          <div class="cloud-item-name">${escapeHtml(p.displayName)} ${p.isVerified ? "✓" : ""}</div>
          <div class="cloud-item-handle">@${escapeHtml(p.username)} • ${p.source === "cloud" ? "Tersinkron Cloud" : "Belum login Cloud"}</div>
        </div>
        <span class="badge ${p.source === "cloud" ? "multi" : "solo"}">${p.source === "cloud" ? "Cloud" : "Tamu"}</span>
      `;
    }
    if (window.ArcadeNet && ArcadeNet.roomCode) ArcadeNet.updateMyProfile(p);
  }

  function gamesList() {
    return GAME_ORDER.map((id) => window.ArcadeGames[id]).filter(Boolean);
  }

  function renderLobby() {
    const list = gamesList().filter((g) => {
      if (currentFilter === "single") return g.supportsSolo;
      if (currentFilter === "multi") return g.maxPlayers >= 2;
      return true;
    });
    $("filterSummary").textContent = T(
      `Menampilkan ${list.length} game • ${currentFilter === "all" ? "Semua mode" : currentFilter === "single" ? "Single Player" : "Multiplayer 2–4P"}`,
      `Showing ${list.length} games • ${currentFilter === "all" ? "All modes" : currentFilter === "single" ? "Single Player" : "Multiplayer 2–4P"}`
    );
    const grid = $("gameGrid");
    grid.innerHTML = "";
    list.forEach((g) => {
      const card = document.createElement("article");
      card.className = "game-card";
      card.style.setProperty("--gc", g.color);
      const pLabel = g.minPlayers === g.maxPlayers
        ? T(`${g.maxPlayers} Pemain`, `${g.maxPlayers} Players`)
        : T(`${g.minPlayers}–${g.maxPlayers} Pemain`, `${g.minPlayers}–${g.maxPlayers} Players`);
      const gName = typeof g.getName === "function" ? g.getName() : g.name;
      const gDesc = typeof g.getDesc === "function" ? g.getDesc() : g.desc;
      card.innerHTML = `
        <div class="game-card-top">
          <div class="game-icon">${g.icon}</div>
          <div style="min-width:0;">
            <div class="game-title">${escapeHtml(gName)}</div>
            <div class="game-badges">
              <span class="badge solo">${T("Single Player", "Single Player")}</span>
              <span class="badge multi">${pLabel}</span>
              ${(g.id === "chess" || g.id === "ludo" || g.id === "pool") ? `<span class="badge hot">${T("Populer", "Popular")}</span>` : ""}
            </div>
          </div>
        </div>
        <p class="game-desc">${escapeHtml(gDesc)}</p>
        <div class="game-actions">
          <button class="btn sm primary" data-act="solo">${T("🤖 Solo vs Bot", "🤖 Solo vs Bot")}</button>
          <button class="btn sm" data-act="local">${T("📱 Lokal 1 HP", "📱 Local Pass")}</button>
          <button class="btn sm cyan full" data-act="p2p">${T(`🌐 Room Online PeerJS (${pLabel})`, `🌐 Online PeerJS Room (${pLabel})`)}</button>
        </div>
      `;
      card.querySelector('[data-act="solo"]').onclick = () => openLaunch(g.id, "solo");
      card.querySelector('[data-act="local"]').onclick = () => openLaunch(g.id, "local");
      card.querySelector('[data-act="p2p"]').onclick = () => openRoomModal(g.id);
      grid.appendChild(card);
    });
  }

  function openModal(id) { $(id).classList.remove("hidden"); }
  function closeModal(id) { $(id).classList.add("hidden"); }

  function openLaunch(gameId, mode) {
    const g = window.ArcadeGames[gameId];
    const defaultCount = mode === "solo" && g.id === "music_match" ? 1 : Math.min(g.maxPlayers, Math.max(g.minPlayers, g.maxPlayers >= 4 ? 4 : 2));
    launchCfg = { gameId, mode, count: defaultCount, difficulty: "medium" };
    $("launchTitle").textContent = `${g.icon} ${g.name}`;
    updateLaunchUi();
    openModal("launchModal");
  }

  function updateLaunchUi() {
    const g = window.ArcadeGames[launchCfg.gameId];
    $("launchModeSolo").className = "btn " + (launchCfg.mode === "solo" ? "primary" : "");
    $("launchModeLocal").className = "btn " + (launchCfg.mode === "local" ? "primary" : "");
    $("launchModeP2P").className = "btn " + (launchCfg.mode === "p2p" ? "cyan" : "");
    const allowSoloPure = g.id === "music_match" && launchCfg.mode === "solo";
    $("launchDiffRow").classList.toggle("hidden", launchCfg.mode !== "solo" || (allowSoloPure && launchCfg.count === 1));
    $("launchPlayersRow").classList.toggle("hidden", launchCfg.mode === "p2p");
    const cRow = $("launchCountButtons");
    cRow.innerHTML = "";
    const startN = allowSoloPure ? 1 : g.minPlayers;
    for (let n = startN; n <= g.maxPlayers; n++) {
      const b = document.createElement("button");
      b.className = "btn sm " + (launchCfg.count === n ? "primary" : "");
      b.textContent = launchCfg.mode === "solo"
        ? (n === 1 ? "Solo Murni (seperti di App)" : `Kamu + ${n - 1} Bot`)
        : `${n} Pemain`;
      b.onclick = () => { launchCfg.count = n; updateLaunchUi(); };
      cRow.appendChild(b);
    }
    document.querySelectorAll("[data-diff]").forEach((b) => {
      b.className = "btn sm " + (b.dataset.diff === launchCfg.difficulty ? "primary" : "");
    });
  }

  function buildLocalPlayers(mode, count) {
    const me = ArcadeCloud.getProfile();
    const list = [{
      id: me.id, username: me.username, displayName: me.displayName, avatarUrl: me.avatarUrl,
      isBot: false, color: PLAYER_COLORS[0],
    }];
    for (let i = 1; i < count; i++) {
      list.push({
        id: null,
        username: mode === "solo" ? `bot${i}` : `p${i + 1}`,
        displayName: mode === "solo" ? BOT_NAMES[i - 1] : `Pemain ${i + 1}`,
        avatarUrl: "", isBot: mode === "solo", color: PLAYER_COLORS[i % PLAYER_COLORS.length],
      });
    }
    return list;
  }

  function launchGame(gameId, mode, players, extra = {}) {
    if (activeGameHandle) { activeGameHandle.destroy(); activeGameHandle = null; }
    const g = window.ArcadeGames[gameId];
    if (!g) return;

    $("lobbyView").classList.add("hidden");
    $("stageView").classList.remove("hidden");
    $("stageTitle").textContent = `${g.icon} ${g.name}`;
    $("stageModeTag").textContent = mode === "solo"
      ? (players.length === 1 ? "Single Player" : `Solo vs ${players.length - 1} Bot (${extra.difficulty || "medium"})`)
      : mode === "local" ? `Lokal ${players.length}P` : `PeerJS P2P • ${ArcadeNet.roomCode || ""}`;
    $("btnCopyRoom").classList.toggle("hidden", mode !== "p2p");
    $("chatSection").classList.toggle("hidden", mode !== "p2p");
    $("btnRestartGame").classList.toggle("hidden", mode === "p2p" && !ArcadeNet.isHost);
    $("gameLayout").classList.toggle("pool-wide", gameId === "pool");
    $("chatBox").innerHTML = "";

    const strip = $("playersStrip");
    strip.innerHTML = players.map((p, i) => `
      <div class="player-chip" id="pchip-${i}" style="--pc:${PLAYER_COLORS[i % PLAYER_COLORS.length]}">
        ${makeAvatarHtml(p)}
        <div class="player-chip-meta">
          <div class="player-chip-name">${escapeHtml(p.displayName)}</div>
          <div class="player-chip-sub">${p.isBot ? "🤖 Bot AI" : (p.username ? "@" + escapeHtml(p.username) : "Pemain")}</div>
        </div>
        <div class="player-chip-score" id="pscore-${i}">0</div>
      </div>`).join("");

    activeCtx = {
      boardHost: $("boardHost"),
      players, mode,
      isHost: mode !== "p2p" ? true : ArcadeNet.isHost,
      myIndex: mode === "p2p" ? ArcadeNet.myPlayerIndex() : 0,
      difficulty: extra.difficulty || "medium",
      seed: extra.seed || Date.now(),
      setStatus: (txt) => { $("statusBanner").textContent = txt; },
      setSideInfo: (html) => { $("sideInfo").innerHTML = html; },
      updateScores: (scores, activeIdx) => {
        scores.forEach((sc, i) => {
          const el = $(`pscore-${i}`);
          const chip = $(`pchip-${i}`);
          if (el) el.textContent = String(sc);
          if (chip) chip.classList.toggle("active", i === activeIdx);
        });
      },
      sendAction: (data) => ArcadeNet.sendAction(data),
      broadcastState: (state) => ArcadeNet.broadcastState(state),
      broadcastAction: (data, fromIdx) => ArcadeNet.broadcastAction(data, fromIdx),
      toast, makeAvatarHtml, escapeHtml,
    };

    activeGameHandle = g.mount(activeCtx);
    window.scrollTo({ top: 0, behavior: "smooth" });
  }

  function backToLobby() {
    if (activeGameHandle) { activeGameHandle.destroy(); activeGameHandle = null; }
    activeCtx = null;
    if (ArcadeNet.roomCode) ArcadeNet.destroy();
    $("stageView").classList.add("hidden");
    $("lobbyView").classList.remove("hidden");
  }

  async function runCloudSearch() {
    await ArcadeCloud.refreshActiveProfile();
    renderTopProfile(ArcadeCloud.getProfile());
    toast("✅ Profil disinkronkan dari Beatles Cloud!");
  }

  function openRoomModal(preselectGameId = null) {
    const sel = $("roomGameSelect");
    sel.innerHTML = gamesList().map((g) => `<option value="${g.id}">${g.icon} ${escapeHtml(g.name)} (${g.minPlayers === g.maxPlayers ? g.maxPlayers + "P" : g.minPlayers + "–" + g.maxPlayers + "P"})</option>`).join("");
    if (preselectGameId) sel.value = preselectGameId;
    const g = window.ArcadeGames[sel.value];
    if (g) $("roomMaxSelect").value = String(g.maxPlayers);
    $("roomChoicePane").classList.remove("hidden");
    $("roomLobbyPane").classList.add("hidden");
    openModal("roomModal");
  }

  function renderRoomLobby(info) {
    $("roomChoicePane").classList.add("hidden");
    $("roomLobbyPane").classList.remove("hidden");
    $("roomCodeText").textContent = info.roomCode || "----";
    $("roomStatusBadge").textContent = `${info.players.length}/${info.maxUsers} Pemain`;
    $("roomPlayersList").innerHTML = info.players.map((p, i) => `
      <div class="cloud-item" style="cursor:default;">
        ${makeAvatarHtml(p)}
        <div class="cloud-item-meta">
          <div class="cloud-item-name">${escapeHtml(p.displayName)} ${p.isHost ? "👑" : ""}</div>
          <div class="cloud-item-handle">@${escapeHtml(p.username || "tamu")}</div>
        </div>
        <span class="badge ${i === 0 ? "solo" : "multi"}">${p.isHost ? "Host" : "Tamu"}</span>
      </div>`).join("");
    $("roomStartGameBtn").classList.toggle("hidden", !info.isHost);
    $("roomHint").textContent = info.isHost
      ? "Bagikan kode ke teman. Jika mulai sendiri, otomatis masuk mode Solo!"
      : "Menunggu Host memulai permainan...";
  }

  ArcadeNet.setHandlers({
    onLobby: (info) => renderRoomLobby(info),
    onStart: ({ gameId, players, seed }) => { closeModal("roomModal"); launchGame(gameId, "p2p", players, { seed }); },
    onAction: (data, fromIdx) => { if (activeGameHandle && activeGameHandle.handleAction) activeGameHandle.handleAction(data, fromIdx); },
    onState: (state) => { if (activeGameHandle && activeGameHandle.applyState) activeGameHandle.applyState(state); },
    onChat: (chat) => {
      const box = $("chatBox");
      const d = document.createElement("div");
      d.className = "chat-msg";
      d.innerHTML = `<b>${escapeHtml(chat.name)}:</b> ${escapeHtml(chat.text)}`;
      box.appendChild(d);
      box.scrollTop = box.scrollHeight;
    },
    onError: (msg) => toast(`⚠️ ${msg}`),
    onClose: (msg) => { toast(msg); if (activeCtx && activeCtx.mode === "p2p") backToLobby(); },
  });

  document.querySelectorAll("[data-close]").forEach((b) => { b.onclick = () => closeModal(b.dataset.close); });
  document.querySelectorAll(".filter-pill").forEach((b) => {
    b.onclick = () => {
      document.querySelectorAll(".filter-pill").forEach((x) => x.classList.remove("active"));
      b.classList.add("active");
      currentFilter = b.dataset.filter;
      renderLobby();
    };
  });
  $("btnMute").onclick = () => {
    const m = ArcadeAudio.toggleMute();
    $("btnMute").textContent = m ? "🔇" : "🔊";
    toast(m ? "Suara dimatikan" : "Suara diaktifkan");
  };
  $("btnMute").textContent = ArcadeAudio.isMuted() ? "🔇" : "🔊";
  $("btnExitApp").onclick = () => {
    if (window.BeatlesNative && typeof window.BeatlesNative.closeArcade === "function") {
      window.BeatlesNative.closeArcade();
    } else {
      backToLobby();
    }
  };
  $("btnOpenCloud").onclick = () => { renderTopProfile(ArcadeCloud.getProfile()); openModal("cloudModal"); };
  $("heroCloudBtn").onclick = () => { renderTopProfile(ArcadeCloud.getProfile()); openModal("cloudModal"); };
  $("cloudSearchBtn").onclick = () => runCloudSearch();
  $("guestSaveBtn").onclick = () => { ArcadeCloud.setGuestName($("guestNameInput").value); toast("Nama tamu disimpan!"); closeModal("cloudModal"); };
  $("heroJoinBtn").onclick = () => openRoomModal();
  $("launchModeSolo").onclick = () => { launchCfg.mode = "solo"; if (launchCfg.gameId === "music_match") launchCfg.count = 1; updateLaunchUi(); };
  $("launchModeLocal").onclick = () => { launchCfg.mode = "local"; if (launchCfg.count < 2) launchCfg.count = 2; updateLaunchUi(); };
  $("launchModeP2P").onclick = () => { closeModal("launchModal"); openRoomModal(launchCfg.gameId); };
  document.querySelectorAll("[data-diff]").forEach((b) => { b.onclick = () => { launchCfg.difficulty = b.dataset.diff; updateLaunchUi(); }; });
  $("launchStartBtn").onclick = () => {
    closeModal("launchModal");
    if (launchCfg.mode === "p2p") { openRoomModal(launchCfg.gameId); return; }
    launchGame(launchCfg.gameId, launchCfg.mode, buildLocalPlayers(launchCfg.mode, launchCfg.count), { difficulty: launchCfg.difficulty });
  };
  $("roomGameSelect").onchange = () => { const g = window.ArcadeGames[$("roomGameSelect").value]; if (g) $("roomMaxSelect").value = String(g.maxPlayers); };
  $("roomCreateBtn").onclick = () => {
    const gameId = $("roomGameSelect").value;
    const g = window.ArcadeGames[gameId];
    ArcadeNet.create(gameId, Math.min(g.maxPlayers, Number($("roomMaxSelect").value) || g.maxPlayers), ArcadeCloud.getProfile());
    toast("Membuat room PeerJS...");
  };
  $("roomJoinBtn").onclick = () => { ArcadeNet.join($("roomJoinInput").value, ArcadeCloud.getProfile()); toast("Menghubungkan ke room..."); };
  $("roomCopyBtn").onclick = () => {
    const code = ArcadeNet.roomCode || "";
    if (window.BeatlesNative && window.BeatlesNative.copyText) window.BeatlesNative.copyText(code);
    else navigator.clipboard?.writeText(code).catch(() => {});
    toast(`Kode ${code} disalin!`);
  };
  $("btnCopyRoom").onclick = () => {
    const code = ArcadeNet.roomCode || "";
    if (window.BeatlesNative && window.BeatlesNative.copyText) window.BeatlesNative.copyText(code);
    else navigator.clipboard?.writeText(code).catch(() => {});
    toast(`Kode ${code} disalin!`);
  };
  $("roomStartGameBtn").onclick = () => {
    const g = window.ArcadeGames[ArcadeNet.gameId];
    const players = ArcadeNet.players.slice();
    if (players.length < 2) {
      const gid = ArcadeNet.gameId;
      ArcadeNet.destroy(); closeModal("roomModal");
      const count = gid === "music_match" ? 1 : Math.min(g.maxPlayers, Math.max(g.minPlayers, g.maxPlayers >= 4 ? 4 : 2));
      toast("Belum ada teman — dimulai dalam mode Single Player!");
      launchGame(gid, "solo", buildLocalPlayers("solo", count), { difficulty: "medium" });
      return;
    }
    ArcadeNet.startGame(players);
  };
  $("roomLeaveBtn").onclick = () => { ArcadeNet.destroy(); closeModal("roomModal"); };
  $("btnBackLobby").onclick = backToLobby;
  $("btnRestartGame").onclick = () => activeGameHandle && activeGameHandle.restart();
  $("chatForm").onsubmit = (e) => {
    e.preventDefault();
    const inp = $("chatInput");
    if (!inp.value.trim()) return;
    ArcadeNet.sendChat(inp.value, ArcadeCloud.getProfile().displayName);
    inp.value = "";
  };

  $("btnLangToggle").onclick = () => {
    if (window.ArcadeI18n) ArcadeI18n.toggle();
    applyStaticI18n();
  };
  if (window.ArcadeI18n) ArcadeI18n.onChange(() => applyStaticI18n());
  ArcadeCloud.onChange(renderTopProfile);
  applyStaticI18n();
  ArcadeCloud.refreshActiveProfile();
})();
