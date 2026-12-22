(function () {
  window.ArcadeGames = window.ArcadeGames || {};

  // Exact song bank & accent palette matching Beatles App Music Match (GameLyricsRepository.kt)
  const SONG_BANK = [
    { key: "hey_jude", title: "Hey Jude", artist: "The Beatles", icon: "🎸", accent: "#38BDF8" },
    { key: "let_it_be", title: "Let It Be", artist: "The Beatles", icon: "🎹", accent: "#8B5CF6" },
    { key: "yellow", title: "Yellow", artist: "Coldplay", icon: "⭐", accent: "#F59E0B" },
    { key: "hati_hati", title: "Hati-Hati di Jalan", artist: "Tulus", icon: "🛣️", accent: "#22C55E" },
    { key: "monokrom", title: "Monokrom", artist: "Tulus", icon: "🎞️", accent: "#14B8A6" },
    { key: "komang", title: "Komang", artist: "Raim Laode", icon: "🌅", accent: "#EC4899" },
    { key: "viva", title: "Viva La Vida", artist: "Coldplay", icon: "👑", accent: "#EF4444" },
    { key: "here_sun", title: "Here Comes The Sun", artist: "The Beatles", icon: "☀️", accent: "#6366F1" },
    { key: "bohemian", title: "Bohemian Rhapsody", artist: "Queen", icon: "🎭", accent: "#A855F7" },
    { key: "nina", title: "Nina", artist: ".Feast", icon: "🌙", accent: "#06B6D4" },
  ];

  const BEST_KEY = "beatles_arcade_mm_best_v1";

  function seededShuffle(arr, seed) {
    const a = arr.slice();
    let s = (seed || Date.now()) >>> 0;
    for (let i = a.length - 1; i > 0; i--) {
      s = (s * 1664525 + 1013904223) >>> 0;
      const j = s % (i + 1);
      [a[i], a[j]] = [a[j], a[i]];
    }
    return a;
  }

  const T = (id, en) => (window.ArcadeI18n ? ArcadeI18n.t(id, en) : id);

  window.ArcadeGames.music_match = {
    id: "music_match",
    name: "Music Match",
    getName: () => "Music Match",
    icon: "🎵",
    color: "#ec4899",
    minPlayers: 2,
    maxPlayers: 4,
    supportsSolo: true,
    desc: "Sama persis seperti Music Match di aplikasi Beatles: balik & pasangkan dua kartu lagu yang sama! Bisa Solo murni atau 2–4P.",
    getDesc: () => T(
      "Sama persis seperti Music Match di aplikasi Beatles: balik & pasangkan dua kartu lagu yang sama! Bisa Solo murni atau 2–4P.",
      "Just like Beatles Music Match: flip & pair matching song cards! Play pure Solo or 2–4P."
    ),
    mount(ctx) {
      const nPlayers = ctx.players.length;
      const isPureSolo = nPlayers === 1;
      let pairCount = 6; // Default 3x4 = 12 tiles (exact match with app MemoryMatchScreen)
      let bestScore = Number(localStorage.getItem(BEST_KEY) || "0");
      let locked = false, destroyed = false, aiTimer = null;

      let state = null;
      function buildState(seed) {
        const picked = seededShuffle(SONG_BANK, seed).slice(0, pairCount);
        const cards = seededShuffle([...picked, ...picked], seed + 13).map((item, idx) => ({
          ...item, idx, faceUp: false, matched: false,
        }));
        state = {
          pairCount, cards, open: [], moves: 0, matchedPairs: 0,
          scores: Array(nPlayers).fill(0), turn: 0, winner: null,
          note: "Balik & pasangkan dua kartu lagu yang sama!",
        };
      }
      buildState(ctx.seed);

      ctx.boardHost.innerHTML = "";
      const sizeRow = document.createElement("div"); sizeRow.className = "row";
      const btn6 = document.createElement("button"); btn6.className = "btn sm primary"; btn6.textContent = T("6 Pasang (3×4 App)", "6 Pairs (3×4 App)");
      const btn8 = document.createElement("button"); btn8.className = "btn sm"; btn8.textContent = T("8 Pasang (4×4)", "8 Pairs (4×4)");
      sizeRow.append(btn6, btn8);

      const statsRow = document.createElement("div"); statsRow.className = "mm-top-stats";
      const grid = document.createElement("div"); grid.className = "mm-grid cols-3";
      ctx.boardHost.append(sizeRow, statsRow, grid);

      btn6.onclick = () => {
        if (ctx.mode === "p2p" && !ctx.isHost) return;
        pairCount = 6; btn6.className = "btn sm primary"; btn8.className = "btn sm";
        buildState(Date.now()); render();
        if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
      };
      btn8.onclick = () => {
        if (ctx.mode === "p2p" && !ctx.isHost) return;
        pairCount = 8; btn8.className = "btn sm primary"; btn6.className = "btn sm";
        buildState(Date.now()); render();
        if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
      };

      function isMyTurn() {
        if (locked || state.winner !== null) return false;
        if (isPureSolo) return true;
        if (ctx.mode === "p2p") return ctx.myIndex === state.turn;
        if (ctx.mode === "solo") return !ctx.players[state.turn].isBot;
        return true;
      }

      function flip(idx) {
        if (locked || state.winner !== null) return;
        const c = state.cards[idx];
        if (!c || c.faceUp || c.matched || state.open.includes(idx)) return;
        c.faceUp = true;
        ArcadeAudio.click();
        state.open.push(idx);
        render();

        if (state.open.length === 2) {
          locked = true;
          state.moves++;
          const [i1, i2] = state.open;
          const a = state.cards[i1], b = state.cards[i2];
          if (a.key === b.key) {
            a.matched = true; b.matched = true;
            state.matchedPairs++;
            state.scores[state.turn] += 100;
            ArcadeAudio.ladder();
            state.note = `✅ Cocok! "${a.title}" — ${a.artist}`;
            state.open = [];
            locked = false;

            if (state.matchedPairs >= state.pairCount) {
              if (isPureSolo) {
                const finalScore = Math.max(150, 900 - Math.max(0, state.moves - state.pairCount) * 35);
                state.scores[0] = finalScore;
                state.winner = 0;
                if (finalScore > bestScore) { bestScore = finalScore; localStorage.setItem(BEST_KEY, String(bestScore)); }
                state.note = `🏆 Selesai! Skor ${finalScore} (${state.moves} langkah)`;
              } else {
                const max = Math.max(...state.scores);
                state.winner = state.scores.indexOf(max);
                state.note = `🏆 ${ctx.players[state.winner].displayName} MENANG Music Match (${max} poin)!`;
              }
              ArcadeAudio.win();
            }
            render();
            if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
            maybeAi();
          } else {
            state.note = `Belum cocok — coba ingat posisi lagunya!`;
            render();
            if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
            setTimeout(() => {
              if (destroyed) return;
              a.faceUp = false; b.faceUp = false;
              state.open = [];
              if (!isPureSolo) state.turn = (state.turn + 1) % nPlayers;
              locked = false;
              render();
              if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
              maybeAi();
            }, 720);
          }
        } else if (ctx.mode === "p2p" && ctx.isHost) {
          ctx.broadcastState(state);
        }
      }

      function maybeAi() {
        clearTimeout(aiTimer);
        if (destroyed || isPureSolo || state.winner !== null || ctx.mode === "p2p") return;
        if (!ctx.players[state.turn].isBot || locked) return;
        aiTimer = setTimeout(() => {
          if (destroyed || locked || state.winner !== null) return;
          const avail = state.cards.filter((c) => !c.matched && !c.faceUp).map((c) => c.idx);
          if (avail.length >= 2) {
            const first = avail[Math.floor(Math.random() * avail.length)];
            flip(first);
            setTimeout(() => {
              if (destroyed || state.winner !== null) return;
              const rest = state.cards.filter((c) => !c.matched && !c.faceUp).map((c) => c.idx);
              const smart = Math.random() < (ctx.difficulty === "hard" ? 0.6 : 0.25);
              const match = smart ? rest.find((i) => state.cards[i].key === state.cards[first].key) : null;
              if (rest.length) flip(match !== null && match !== undefined ? match : rest[Math.floor(Math.random() * rest.length)]);
            }, 460);
          }
        }, 540);
      }

      function render() {
        grid.className = "mm-grid " + (state.pairCount === 6 ? "cols-3" : "cols-4");
        statsRow.innerHTML = `
          <div class="mm-stat-pill"><small>${T("Pasangan", "Pairs")}</small><strong>${state.matchedPairs} / ${state.pairCount}</strong></div>
          <div class="mm-stat-pill"><small>${T("Langkah", "Moves")}</small><strong>${state.moves}</strong></div>
          <div class="mm-stat-pill"><small>${isPureSolo ? T("Rekor", "Best") : T("Giliran", "Turn")}</small><strong>${isPureSolo ? bestScore : ctx.escapeHtml(ctx.players[state.turn].displayName.slice(0, 8))}</strong></div>
        `;
        grid.innerHTML = "";
        state.cards.forEach((c) => {
          const el = document.createElement("div");
          el.className = "mm-card" + (c.faceUp || c.matched ? " open" : "") + (c.matched ? " matched" : "");
          el.style.setProperty("--ca", c.accent);
          el.innerHTML = `
            <div class="mm-face mm-back">?</div>
            <div class="mm-face mm-front">
              <div class="mm-art">${c.icon}</div>
              <div class="mm-song-title">${ctx.escapeHtml(c.title)}</div>
              <div class="mm-song-artist">${ctx.escapeHtml(c.artist)}</div>
            </div>`;
          el.onclick = () => {
            if (!isMyTurn() || c.faceUp || c.matched) return;
            if (ctx.mode === "p2p") { ctx.sendAction({ type: "flip", idx: c.idx }); if (ctx.isHost) flip(c.idx); }
            else flip(c.idx);
          };
          grid.appendChild(el);
        });
        ctx.updateScores(state.scores.slice(), state.winner !== null ? -1 : state.turn);
        ctx.setStatus(state.winner !== null ? state.note : (isPureSolo ? state.note : `Giliran ${ctx.players[state.turn].displayName} • ${state.note}`));
        ctx.setSideInfo(`Diadaptasi langsung dari game <b>Music Match</b> di aplikasi Beatles:<br>Balik &amp; pasangkan dua kartu lagu yang sama persis!<br>${isPureSolo ? `Rumus skor: <code>max(150, 900 - extra × 35)</code>` : `Setiap pasangan cocok: <b>+100 poin &amp; lanjut giliran!</b>`}`);
      }

      render();
      maybeAi();

      return {
        destroy() { destroyed = true; clearTimeout(aiTimer); },
        restart() {
          locked = false;
          buildState(Date.now());
          if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
          render(); maybeAi();
        },
        handleAction(data, fromIdx) {
          if (data && data.type === "flip" && ctx.isHost && fromIdx === state.turn) flip(data.idx);
        },
        applyState(ns) { if (!ns || !ns.cards) return; state = ns; pairCount = ns.pairCount || pairCount; render(); },
      };
    },
  };
})();
