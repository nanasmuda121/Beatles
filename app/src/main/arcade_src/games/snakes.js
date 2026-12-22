(function () {
  window.ArcadeGames = window.ArcadeGames || {};

  const LADDERS = { 4: 14, 9: 31, 20: 38, 28: 84, 40: 59, 51: 67, 63: 81, 71: 91 };
  const SNAKES = { 17: 7, 54: 34, 62: 19, 64: 60, 87: 24, 93: 73, 95: 75, 99: 78 };
  const COLORS = ["#e62e2d", "#2563eb", "#16a34a", "#f59e0b"];
  const COLOR_DARK = ["#991b1b", "#1e3a8a", "#14532d", "#b45309"];
  const TILE_PAL = ["#fef3c7", "#dbeafe", "#dcfce7", "#fce7f3", "#ede9fe"];
  const PIP_MAP = { 1:[4], 2:[0,8], 3:[0,4,8], 4:[0,2,6,8], 5:[0,2,4,6,8], 6:[0,2,3,5,6,8] };

  function makeDiceEl(val, onClick) {
    const d = document.createElement("div"); d.className = "dice-3d";
    const active = new Set(PIP_MAP[val || 1]);
    for (let i = 0; i < 9; i++) {
      const pip = document.createElement("span");
      pip.className = "dice-pip" + (active.has(i) ? " on" : "") + (val === 1 ? " red" : "");
      d.appendChild(pip);
    }
    if (onClick) d.onclick = onClick;
    return d;
  }

  function sqCenter(sq) {
    const idx = Math.max(1, Math.min(100, sq)) - 1;
    const rb = Math.floor(idx / 10);
    const colRaw = idx % 10;
    const col = rb % 2 === 0 ? colRaw : 9 - colRaw;
    return { x: (col + 0.5) * 10, y: ((9 - rb) + 0.5) * 10 };
  }

  function pawnStandeeSvg(player, idx) {
    const col = COLORS[idx], dark = COLOR_DARK[idx];
    const cid = `snclip-${idx}-${Math.floor(Math.random()*1e6)}`;
    const init = (player.displayName || "P")[0].toUpperCase();
    const head = player.avatarUrl
      ? `<defs><clipPath id="${cid}"><circle cx="20" cy="15" r="10.2"/></clipPath></defs>
         <image href="${player.avatarUrl}" x="9.8" y="4.8" width="20.4" height="20.4" preserveAspectRatio="xMidYMid slice" clip-path="url(#${cid})"/>`
      : `<text x="20" y="19" text-anchor="middle" font-family="Inter,sans-serif" font-weight="900" font-size="11" fill="#fff">${init}</text>`;
    return `<svg viewBox="0 0 40 54" xmlns="http://www.w3.org/2000/svg">
      <ellipse cx="20" cy="49" rx="13" ry="4" fill="rgba(0,0,0,0.34)"/>
      <path d="M9 48 C9 40 13 31 15 27 L25 27 C27 31 31 40 31 48 Z" fill="${col}" stroke="#fff" stroke-width="2"/>
      <rect x="11" y="45" width="18" height="4" rx="2" fill="${dark}"/>
      <circle cx="20" cy="15" r="12" fill="${dark}" stroke="#fff" stroke-width="2.2"/>
      ${head}
      <circle cx="20" cy="15" r="10.4" fill="none" stroke="rgba(255,255,255,0.45)" stroke-width="1"/>
    </svg>`;
  }

  function buildOverlaySvg() {
    let s = `<svg viewBox="0 0 100 100" class="sn-overlay" xmlns="http://www.w3.org/2000/svg">`;
    // Realistic wooden ladders with shadows
    Object.entries(LADDERS).forEach(([a, b]) => {
      const p1 = sqCenter(+a), p2 = sqCenter(+b);
      const dx = p2.x - p1.x, dy = p2.y - p1.y, len = Math.hypot(dx, dy);
      const nx = (-dy / len) * 1.55, ny = (dx / len) * 1.55;
      // Drop shadow
      s += `<line x1="${p1.x+nx+0.5}" y1="${p1.y+ny+0.7}" x2="${p2.x+nx+0.5}" y2="${p2.y+ny+0.7}" stroke="rgba(0,0,0,0.22)" stroke-width="1.3" stroke-linecap="round"/>`;
      s += `<line x1="${p1.x-nx+0.5}" y1="${p1.y-ny+0.7}" x2="${p2.x-nx+0.5}" y2="${p2.y-ny+0.7}" stroke="rgba(0,0,0,0.22)" stroke-width="1.3" stroke-linecap="round"/>`;
      const steps = Math.max(4, Math.floor(len / 4.4));
      for (let i = 1; i < steps; i++) {
        const t = i / steps, cx = p1.x + dx * t, cy = p1.y + dy * t;
        s += `<line x1="${cx+nx}" y1="${cy+ny}" x2="${cx-nx}" y2="${cy-ny}" stroke="#d97706" stroke-width="0.9" stroke-linecap="round"/>`;
        s += `<line x1="${cx+nx}" y1="${cy+ny-0.18}" x2="${cx-nx}" y2="${cy-ny-0.18}" stroke="#fde68a" stroke-width="0.25"/>`;
      }
      s += `<line x1="${p1.x+nx}" y1="${p1.y+ny}" x2="${p2.x+nx}" y2="${p2.y+ny}" stroke="#78350f" stroke-width="1.15" stroke-linecap="round"/>`;
      s += `<line x1="${p1.x-nx}" y1="${p1.y-ny}" x2="${p2.x-nx}" y2="${p2.y-ny}" stroke="#78350f" stroke-width="1.15" stroke-linecap="round"/>`;
      s += `<line x1="${p1.x+nx}" y1="${p1.y+ny}" x2="${p2.x+nx}" y2="${p2.y+ny}" stroke="#b45309" stroke-width="0.45"/>`;
      s += `<line x1="${p1.x-nx}" y1="${p1.y-ny}" x2="${p2.x-nx}" y2="${p2.y-ny}" stroke="#b45309" stroke-width="0.45"/>`;
    });

    // Illustrated layered snakes with eyes and forked tongues
    const sPal = [["#dc2626","#fde047"],["#15803d","#bef264"],["#7e22ce","#f0abfc"],["#c2410c","#fed7aa"]];
    Object.entries(SNAKES).forEach(([a, b], idx) => {
      const p1 = sqCenter(+a), p2 = sqCenter(+b);
      const mx = (p1.x + p2.x) / 2, my = (p1.y + p2.y) / 2;
      const sway = idx % 2 === 0 ? 12 : -12;
      const c1x = mx + sway, c1y = p1.y + (p2.y - p1.y) * 0.28;
      const c2x = mx - sway, c2y = p1.y + (p2.y - p1.y) * 0.72;
      const d = `M ${p1.x} ${p1.y} C ${c1x} ${c1y}, ${c2x} ${c2y}, ${p2.x} ${p2.y}`;
      const [main, spot] = sPal[idx % sPal.length];
      // Shadow
      s += `<path d="${d}" fill="none" stroke="rgba(0,0,0,0.25)" stroke-width="3.2" stroke-linecap="round" transform="translate(0.5,0.7)"/>`;
      // Body outline + core + pattern
      s += `<path d="${d}" fill="none" stroke="#1e293b" stroke-width="3.1" stroke-linecap="round"/>`;
      s += `<path d="${d}" fill="none" stroke="${main}" stroke-width="2.4" stroke-linecap="round"/>`;
      s += `<path d="${d}" fill="none" stroke="${spot}" stroke-width="0.85" stroke-dasharray="1.4 2.8" stroke-linecap="round"/>`;
      // Forked tongue + head
      const ang = Math.atan2(c1y - p1.y, c1x - p1.x) + Math.PI;
      const tx = p1.x + Math.cos(ang) * 3.1, ty = p1.y + Math.sin(ang) * 3.1;
      s += `<path d="M ${p1.x} ${p1.y} L ${tx} ${ty} M ${tx} ${ty} L ${tx+Math.cos(ang+0.5)*1.4} ${ty+Math.sin(ang+0.5)*1.4} M ${tx} ${ty} L ${tx+Math.cos(ang-0.5)*1.4} ${ty+Math.sin(ang-0.5)*1.4}" stroke="#ef4444" stroke-width="0.35" fill="none" stroke-linecap="round"/>`;
      s += `<circle cx="${p1.x}" cy="${p1.y}" r="2.6" fill="${main}" stroke="#1e293b" stroke-width="0.45"/>`;
      s += `<circle cx="${p1.x-0.85}" cy="${p1.y-0.55}" r="0.65" fill="#fff"/><circle cx="${p1.x+0.85}" cy="${p1.y-0.55}" r="0.65" fill="#fff"/>`;
      s += `<circle cx="${p1.x-0.85}" cy="${p1.y-0.55}" r="0.3" fill="#000"/><circle cx="${p1.x+0.85}" cy="${p1.y-0.55}" r="0.3" fill="#000"/>`;
    });
    s += `</svg>`;
    return s;
  }

  function spawnConfetti(container) {
    const layer = document.createElement("div"); layer.className = "confetti-layer";
    const cols = ["#ef4444","#f59e0b","#22c55e","#3b82f6","#ec4899","#fde047"];
    for (let i = 0; i < 42; i++) {
      const bit = document.createElement("div");
      bit.className = "confetti-bit";
      bit.style.left = `${Math.random() * 100}%`;
      bit.style.background = cols[i % cols.length];
      bit.style.animationDelay = `${Math.random() * 0.6}s`;
      bit.style.animationDuration = `${1.5 + Math.random() * 1.1}s`;
      layer.appendChild(bit);
    }
    container.appendChild(layer);
    setTimeout(() => layer.remove(), 3200);
  }

  const T = (id, en) => (window.ArcadeI18n ? ArcadeI18n.t(id, en) : id);

  window.ArcadeGames.snakes = {
    id: "snakes",
    name: "Ular Tangga",
    getName: () => T("Ular Tangga", "Snakes & Ladders"),
    icon: "🐍",
    color: "#16a34a",
    minPlayers: 2,
    maxPlayers: 4,
    supportsSolo: true,
    desc: "Pion standee 3D dengan foto profil Cloud di kepala, tangga kayu 3D, ular bergambar + lidah, animasi lompat & konfeti!",
    getDesc: () => T(
      "Pion standee 3D dengan foto profil Cloud di kepala, tangga kayu 3D, ular bergambar + lidah, animasi lompat & konfeti!",
      "3D standee pawns with Cloud avatar heads, wooden ladders, illustrated snakes, hop/slide animations & confetti!"
    ),
    mount(ctx) {
      const nPlayers = ctx.players.length;
      let state = { pos: Array(nPlayers).fill(1), turn: 0, dice: 6, winner: null, note: "Ketuk dadu untuk melompat ke 100!" };
      let busy = false, destroyed = false, aiTimer = null;

      ctx.boardHost.innerHTML = "";
      const wrap = document.createElement("div"); wrap.className = "sn-wrap";
      const boardWrap = document.createElement("div"); boardWrap.className = "sn-board-wrap";
      const grid = document.createElement("div"); grid.className = "sn-grid";
      for (let rTop = 0; rTop < 10; rTop++) {
        const rb = 9 - rTop;
        for (let c = 0; c < 10; c++) {
          const sq = rb * 10 + (rb % 2 === 0 ? c + 1 : 10 - c);
          const cell = document.createElement("div");
          cell.className = "sn-cell";
          cell.style.background = sq === 100 ? "linear-gradient(135deg,#fde047,#f59e0b)" : TILE_PAL[(sq + rb) % TILE_PAL.length];
          cell.textContent = sq === 100 ? "🏆100" : String(sq);
          grid.appendChild(cell);
        }
      }
      const ovHolder = document.createElement("div"); ovHolder.innerHTML = buildOverlaySvg();
      const tokensLayer = document.createElement("div"); tokensLayer.className = "sn-tokens";
      const pawnEls = ctx.players.map((p, i) => {
        const el = document.createElement("div");
        el.className = "sn-pawn";
        el.innerHTML = pawnStandeeSvg(p, i);
        tokensLayer.appendChild(el);
        return el;
      });
      boardWrap.append(grid, ovHolder.firstElementChild, tokensLayer);

      const dicePanel = document.createElement("div"); dicePanel.className = "dice-panel";
      const diceSlot = document.createElement("div");
      const meta = document.createElement("div"); meta.className = "col"; meta.style.gap = "4px";
      const turnLbl = document.createElement("div"); turnLbl.style.cssText = "font-size:13px;font-weight:800;";
      const rollBtn = document.createElement("button"); rollBtn.className = "btn green sm"; rollBtn.textContent = "🎲 Lempar Dadu";
      meta.append(turnLbl, rollBtn);
      dicePanel.append(diceSlot, meta);
      wrap.append(boardWrap, dicePanel);
      ctx.boardHost.appendChild(wrap);

      const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
      function isMyTurn() {
        if (state.winner !== null || busy) return false;
        if (ctx.mode === "p2p") return ctx.myIndex === state.turn;
        if (ctx.mode === "solo") return !ctx.players[state.turn].isBot;
        return true;
      }

      function positionPawns(animIdx = -1, cls = "") {
        state.pos.forEach((sq, i) => {
          const p = sqCenter(sq);
          const ox = i % 2 === 0 ? -2.0 : 2.0;
          const oy = i < 2 ? -1.2 : 1.8;
          const el = pawnEls[i];
          el.classList.remove("hop", "slide", "climb", "active");
          if (i === state.turn && state.winner === null) el.classList.add("active");
          if (i === animIdx && cls) { void el.offsetWidth; el.classList.add(cls); }
          el.style.left = `${p.x + ox}%`;
          el.style.top = `${p.y + oy}%`;
        });
      }

      function render(rolling = false) {
        positionPawns();
        diceSlot.innerHTML = "";
        const dEl = makeDiceEl(state.dice || 6, triggerRoll);
        if (rolling) dEl.classList.add("rolling");
        diceSlot.appendChild(dEl);
        turnLbl.textContent = ctx.players[state.turn].displayName;
        turnLbl.style.color = COLORS[state.turn];
        rollBtn.textContent = T("🎲 Lempar Dadu", "🎲 Roll Dice");
        rollBtn.disabled = busy || !isMyTurn() || state.winner !== null;
        ctx.updateScores(state.pos.slice(), state.winner !== null ? -1 : state.turn);
        ctx.setStatus(state.winner !== null ? state.note : `${T("Giliran", "Turn:")} ${ctx.players[state.turn].displayName} • ${state.note}`);
        ctx.setSideInfo(`<div style="margin-bottom:8px;">🪜 <b>${T("Tangga", "Ladders")}:</b> ${Object.entries(LADDERS).map(([a,b])=>`${a}→${b}`).join(", ")}</div><div>🐍 <b>${T("Ular", "Snakes")}:</b> ${Object.entries(SNAKES).map(([a,b])=>`${a}→${b}`).join(", ")}</div>`);
      }

      function triggerRoll() {
        if (busy || !isMyTurn()) return;
        const d = 1 + Math.floor(Math.random() * 6);
        if (ctx.mode === "p2p") { ctx.sendAction({ type: "roll", dice: d }); if (ctx.isHost) doRoll(d); }
        else doRoll(d);
      }
      rollBtn.onclick = triggerRoll;

      async function doRoll(forcedDice = null) {
        if (busy || state.winner !== null) return;
        busy = true;
        const pIdx = state.turn, d = forcedDice || (1 + Math.floor(Math.random() * 6));
        ArcadeAudio.dice();
        render(true);
        await sleep(420);
        if (destroyed) return;
        state.dice = d;
        diceSlot.innerHTML = ""; diceSlot.appendChild(makeDiceEl(d, triggerRoll));

        let target = state.pos[pIdx] + d;
        if (target > 100) target = 100 - (target - 100);
        const dir = target >= state.pos[pIdx] ? 1 : -1;
        while (state.pos[pIdx] !== target) {
          state.pos[pIdx] += dir;
          ArcadeAudio.click();
          positionPawns(pIdx, "hop");
          await sleep(195);
          if (destroyed) return;
        }

        if (LADDERS[state.pos[pIdx]]) {
          const to = LADDERS[state.pos[pIdx]];
          state.note = `🪜 ${ctx.players[pIdx].displayName} memanjat tangga ${state.pos[pIdx]}→${to}!`;
          ArcadeAudio.ladder();
          state.pos[pIdx] = to;
          positionPawns(pIdx, "climb");
          await sleep(660);
        } else if (SNAKES[state.pos[pIdx]]) {
          const to = SNAKES[state.pos[pIdx]];
          state.note = `🐍 Waduh! ${ctx.players[pIdx].displayName} meluncur turun ular ${state.pos[pIdx]}→${to}!`;
          ArcadeAudio.snake();
          state.pos[pIdx] = to;
          positionPawns(pIdx, "slide");
          await sleep(740);
        } else {
          state.note = `${ctx.players[pIdx].displayName} berada di kotak ${state.pos[pIdx]}.`;
        }

        if (state.pos[pIdx] === 100) {
          state.winner = pIdx;
          state.note = `🏆 ${ctx.players[pIdx].displayName} JUARA ULAR TANGGA!`;
          ArcadeAudio.win();
          spawnConfetti(ctx.boardHost);
        } else if (d === 6) {
          state.note += " Angka 6, lempar lagi!";
        } else {
          state.turn = (state.turn + 1) % nPlayers;
        }
        busy = false;
        render();
        if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
        maybeAi();
      }

      function maybeAi() {
        clearTimeout(aiTimer);
        if (destroyed || state.winner !== null || ctx.mode === "p2p") return;
        if (!ctx.players[state.turn].isBot) return;
        aiTimer = setTimeout(() => { if (!destroyed && !busy && state.winner === null) doRoll(); }, 580);
      }

      render();
      maybeAi();

      return {
        destroy() { destroyed = true; clearTimeout(aiTimer); },
        restart() {
          state = { pos: Array(nPlayers).fill(1), turn: 0, dice: 6, winner: null, note: "Ketuk dadu untuk melompat ke 100!" };
          busy = false;
          if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
          render(); maybeAi();
        },
        handleAction(data, fromIdx) {
          if (data && data.type === "roll" && ctx.isHost && fromIdx === state.turn) doRoll(data.dice);
        },
        applyState(ns) {
          if (!ns || !ns.pos) return;
          const prevW = state.winner;
          state = ns; busy = false; render();
          if (prevW === null && state.winner !== null) spawnConfetti(ctx.boardHost);
        },
      };
    },
  };
})();
