(function () {
  window.ArcadeGames = window.ArcadeGames || {};

  // Classic 15x15 Ludo path (52 outer squares)
  const OUTER = [
    [6,1],[6,2],[6,3],[6,4],[6,5],
    [5,6],[4,6],[3,6],[2,6],[1,6],[0,6],
    [0,7],[0,8],
    [1,8],[2,8],[3,8],[4,8],[5,8],
    [6,9],[6,10],[6,11],[6,12],[6,13],[6,14],
    [7,14],[8,14],
    [8,13],[8,12],[8,11],[8,10],[8,9],
    [9,8],[10,8],[11,8],[12,8],[13,8],[14,8],
    [14,7],[14,6],
    [13,6],[12,6],[11,6],[10,6],[9,6],
    [8,5],[8,4],[8,3],[8,2],[8,1],[8,0],
    [7,0],[6,0],
  ];
  const HOME_LANES = [
    [[7,1],[7,2],[7,3],[7,4],[7,5],[7,6]],
    [[1,7],[2,7],[3,7],[4,7],[5,7],[6,7]],
    [[7,13],[7,12],[7,11],[7,10],[7,9],[7,8]],
    [[13,7],[12,7],[11,7],[10,7],[9,7],[8,7]],
  ];
  const START_OFFSET = [0, 13, 26, 39];
  const SAFE_CELLS = new Set([0, 8, 13, 21, 26, 34, 39, 47]);
  const COLORS = ["#e62e2d", "#00a650", "#f8c301", "#1e88e5"];
  const COLOR_DARK = ["#991b1b", "#046c34", "#b48300", "#0d47a1"];
  const COLOR_NAMES = ["Merah", "Hijau", "Kuning", "Biru"];
  const BASE_SLOTS = [
    [[1.85,1.85],[1.85,4.15],[4.15,1.85],[4.15,4.15]],
    [[1.85,10.85],[1.85,13.15],[4.15,10.85],[4.15,13.15]],
    [[10.85,10.85],[10.85,13.15],[13.15,10.85],[13.15,13.15]],
    [[10.85,1.85],[10.85,4.15],[13.15,1.85],[13.15,4.15]],
  ];
  const AVATAR_POS = [[3, 3], [3, 12], [12, 12], [12, 3]];

  const PIP_MAP = {
    1: [4], 2: [0, 8], 3: [0, 4, 8], 4: [0, 2, 6, 8], 5: [0, 2, 4, 6, 8], 6: [0, 2, 3, 5, 6, 8],
  };

  function makeDiceEl(val, onClick) {
    const d = document.createElement("div");
    d.className = "dice-3d";
    const active = new Set(PIP_MAP[val || 1]);
    for (let i = 0; i < 9; i++) {
      const pip = document.createElement("span");
      pip.className = "dice-pip" + (active.has(i) ? " on" : "") + (val === 1 ? " red" : "");
      d.appendChild(pip);
    }
    if (onClick) d.onclick = onClick;
    return d;
  }

  function pinSvg(col, dark, label) {
    return `<svg viewBox="0 0 40 50" xmlns="http://www.w3.org/2000/svg">
      <ellipse cx="20" cy="44" rx="13" ry="5" fill="rgba(0,0,0,0.28)"/>
      <path d="M20 4 C10.5 4 4 11.2 4 20 C4 30.8 14.5 37.5 20 44 C25.5 37.5 36 30.8 36 20 C36 11.2 29.5 4 20 4 Z" fill="${col}" stroke="#ffffff" stroke-width="2.6"/>
      <path d="M20 7 C12 7 7 12.6 7 20 C7 28 14.2 33.8 20 39.5" fill="none" stroke="${dark}" stroke-width="1.2" opacity="0.28"/>
      <circle cx="20" cy="19.5" r="8.2" fill="#ffffff" stroke="${dark}" stroke-width="1.4"/>
      <text x="20" y="23.5" text-anchor="middle" font-family="Inter,sans-serif" font-weight="900" font-size="11" fill="${dark}">${label}</text>
      <ellipse cx="13.5" cy="12" rx="3.2" ry="1.8" transform="rotate(-35 13.5 12)" fill="rgba(255,255,255,0.55)"/>
    </svg>`;
  }

  function buildBoardSvg() {
    let s = `<svg class="lk-svg-bg" viewBox="0 0 15 15" xmlns="http://www.w3.org/2000/svg">`;
    s += `<rect width="15" height="15" fill="#fdfdf8"/>`;

    // Grid lines for paths
    for (let i = 0; i <= 15; i++) {
      s += `<line x1="${i}" y1="0" x2="${i}" y2="15" stroke="#cbd5e1" stroke-width="0.04"/>`;
      s += `<line x1="0" y1="${i}" x2="15" y2="${i}" stroke="#cbd5e1" stroke-width="0.04"/>`;
    }

    // Colored Home Lanes + Start squares
    HOME_LANES.forEach((lane, p) => {
      lane.slice(0, 5).forEach(([r, c]) => {
        s += `<rect x="${c}" y="${r}" width="1" height="1" fill="${COLORS[p]}" stroke="#fff" stroke-width="0.05"/>`;
      });
      const [sr, sc] = OUTER[START_OFFSET[p]];
      s += `<rect x="${sc}" y="${sr}" width="1" height="1" fill="${COLORS[p]}" stroke="#fff" stroke-width="0.05"/>`;
    });

    // Safe Stars
    const starPath = (cx, cy, r) => {
      let pts = [];
      for (let i = 0; i < 10; i++) {
        const ang = (i * Math.PI) / 5 - Math.PI / 2;
        const rr = i % 2 === 0 ? r : r * 0.42;
        pts.push(`${(cx + Math.cos(ang) * rr).toFixed(3)},${(cy + Math.sin(ang) * rr).toFixed(3)}`);
      }
      return `<polygon points="${pts.join(" ")}" fill="none" stroke="#475569" stroke-width="0.06"/>`;
    };
    SAFE_CELLS.forEach((idx) => {
      const [r, c] = OUTER[idx];
      const isStart = START_OFFSET.includes(idx);
      if (isStart) {
        s += `<polygon points="${c+0.5},${r+0.16} ${c+0.59},${r+0.39} ${c+0.84},${r+0.39} ${c+0.64},${r+0.54} ${c+0.71},${r+0.79} ${c+0.5},${r+0.64} ${c+0.29},${r+0.79} ${c+0.36},${r+0.54} ${c+0.16},${r+0.39} ${c+0.41},${r+0.39}" fill="#ffffff" opacity="0.92"/>`;
      } else {
        s += `<rect x="${c}" y="${r}" width="1" height="1" fill="#e2e8f0" stroke="#cbd5e1" stroke-width="0.04"/>`;
        s += starPath(c + 0.5, r + 0.5, 0.36);
      }
    });

    // Home entry arrows
    s += `<path d="M0.3 7.5 L0.72 7.5 M0.56 7.3 L0.75 7.5 L0.56 7.7" stroke="${COLORS[0]}" stroke-width="0.1" fill="none" stroke-linecap="round" stroke-linejoin="round"/>`;
    s += `<path d="M7.5 0.3 L7.5 0.72 M7.3 0.56 L7.5 0.75 L7.7 0.56" stroke="${COLORS[1]}" stroke-width="0.1" fill="none" stroke-linecap="round" stroke-linejoin="round"/>`;
    s += `<path d="M14.7 7.5 L14.28 7.5 M14.44 7.3 L14.25 7.5 L14.44 7.7" stroke="${COLORS[2]}" stroke-width="0.1" fill="none" stroke-linecap="round" stroke-linejoin="round"/>`;
    s += `<path d="M7.5 14.7 L7.5 14.28 M7.3 14.44 L7.5 14.25 L7.7 14.44" stroke="${COLORS[3]}" stroke-width="0.1" fill="none" stroke-linecap="round" stroke-linejoin="round"/>`;

    // 4 Corner Houses (Play Store style)
    const houses = [[0, 0, 0], [0, 9, 1], [9, 9, 2], [9, 0, 3]];
    houses.forEach(([hr, hc, p]) => {
      s += `<rect x="${hc}" y="${hr}" width="6" height="6" fill="${COLORS[p]}" stroke="#ffffff" stroke-width="0.12"/>`;
      s += `<rect x="${hc + 0.9}" y="${hr + 0.9}" width="4.2" height="4.2" rx="0.55" fill="#ffffff" stroke="${COLOR_DARK[p]}" stroke-width="0.06"/>`;
      BASE_SLOTS[p].forEach(([sr, sc]) => {
        s += `<circle cx="${sc}" cy="${sr}" r="0.62" fill="${COLORS[p]}" stroke="${COLOR_DARK[p]}" stroke-width="0.07"/>`;
        s += `<circle cx="${sc}" cy="${sr}" r="0.44" fill="#ffffff" opacity="0.28"/>`;
      });
    });

    // Center 4-color Finish Triangles
    s += `<polygon points="6,6 7.5,7.5 6,9" fill="${COLORS[0]}" stroke="#fff" stroke-width="0.08"/>`;
    s += `<polygon points="6,6 9,6 7.5,7.5" fill="${COLORS[1]}" stroke="#fff" stroke-width="0.08"/>`;
    s += `<polygon points="9,6 9,9 7.5,7.5" fill="${COLORS[2]}" stroke="#fff" stroke-width="0.08"/>`;
    s += `<polygon points="6,9 9,9 7.5,7.5" fill="${COLORS[3]}" stroke="#fff" stroke-width="0.08"/>`;
    s += `<circle cx="7.5" cy="7.5" r="0.46" fill="#fff"/>`;
    s += `<text x="7.5" y="7.72" text-anchor="middle" font-size="0.5" fill="#0f172a">🏆</text>`;

    s += `</svg>`;
    return s;
  }

  function cellCenterPct(playerIdx, step, tokenIdx) {
    if (step === -1) {
      const [r, c] = BASE_SLOTS[playerIdx][tokenIdx];
      return { x: (c / 15) * 100, y: (r / 15) * 100 };
    }
    if (step < 51) {
      const [r, c] = OUTER[(START_OFFSET[playerIdx] + step) % 52];
      return { x: ((c + 0.5) / 15) * 100, y: ((r + 0.5) / 15) * 100 };
    }
    if (step <= 55) {
      const [r, c] = HOME_LANES[playerIdx][step - 51];
      return { x: ((c + 0.5) / 15) * 100, y: ((r + 0.5) / 15) * 100 };
    }
    return { x: 50 + (playerIdx % 2 === 0 ? -2.2 : 2.2), y: 50 + (playerIdx < 2 ? -2.2 : 2.2) };
  }

  const T = (id, en) => (window.ArcadeI18n ? ArcadeI18n.t(id, en) : id);
  const cName = (i) => T(COLOR_NAMES[i], ["Red", "Green", "Yellow", "Blue"][i]);

  window.ArcadeGames.ludo = {
    id: "ludo",
    name: "Ludo",
    getName: () => "Ludo",
    icon: "🎲",
    color: "#e62e2d",
    minPlayers: 2,
    maxPlayers: 4,
    supportsSolo: true,
    desc: "Desain ala Ludo Play Store: papan 15×15 tajam, bidak pin 3D glossy, dadu pip 3D, bintang aman & avatar Cloud di base!",
    getDesc: () => T(
      "Desain ala Ludo Play Store: papan 15×15 tajam, bidak pin 3D glossy, dadu pip 3D, bintang aman & avatar Cloud di base!",
      "Play Store Ludo style: sharp 15×15 board, glossy 3D pins, 3D pip dice, safe stars & Cloud avatar yards!"
    ),
    mount(ctx) {
      const nPlayers = ctx.players.length;
      let state = {
        tokens: Array.from({ length: nPlayers }, () => [-1, -1, -1, -1]),
        turn: 0, dice: 6, rolled: false, winner: null,
        note: "Ketuk dadu untuk mulai!",
      };
      let rolling = false, moving = false, destroyed = false, aiTimer = null;

      ctx.boardHost.innerHTML = "";
      const wrap = document.createElement("div"); wrap.className = "lk-wrap";
      const boardEl = document.createElement("div"); boardEl.className = "lk-board";
      boardEl.innerHTML = buildBoardSvg();

      // Corner player avatars inside each home yard
      ctx.players.forEach((p, idx) => {
        const [ar, ac] = AVATAR_POS[idx];
        const av = document.createElement("div");
        av.className = "lk-base-avatar";
        av.style.left = `${(ac / 15) * 100}%`;
        av.style.top = `${(ar / 15) * 100}%`;
        av.style.borderColor = "#fff";
        av.style.background = COLOR_DARK[idx];
        if (p.avatarUrl) {
          const img = document.createElement("img");
          img.src = p.avatarUrl; img.alt = p.displayName;
          img.onerror = () => { img.remove(); av.textContent = (p.displayName || "P")[0].toUpperCase(); };
          av.appendChild(img);
        } else av.textContent = (p.displayName || "P")[0].toUpperCase();
        boardEl.appendChild(av);
      });

      const tokensLayer = document.createElement("div"); tokensLayer.className = "lk-tokens";
      boardEl.appendChild(tokensLayer);

      const dicePanel = document.createElement("div"); dicePanel.className = "dice-panel";
      const turnAvatar = document.createElement("div"); turnAvatar.className = "dice-avatar";
      const turnProfile = document.createElement("div"); turnProfile.className = "dice-turn-profile";
      const diceMeta = document.createElement("div"); diceMeta.className = "col"; diceMeta.style.gap = "2px"; diceMeta.style.minWidth = "0";
      const turnLabel = document.createElement("div"); turnLabel.className = "dice-turn-name";
      const turnSub = document.createElement("div"); turnSub.className = "dice-turn-sub";
      const rollBtn = document.createElement("button"); rollBtn.className = "btn primary sm"; rollBtn.textContent = "🎲 Putar";
      diceMeta.append(turnLabel, turnSub);
      turnProfile.append(turnAvatar, diceMeta);
      const diceSlot = document.createElement("div");
      dicePanel.append(turnProfile, diceSlot, rollBtn);
      wrap.append(boardEl, dicePanel);
      ctx.boardHost.appendChild(wrap);

      const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
      function isMyTurn() {
        if (state.winner !== null || rolling || moving) return false;
        if (ctx.mode === "p2p") return ctx.myIndex === state.turn;
        if (ctx.mode === "solo") return !ctx.players[state.turn].isBot;
        return true;
      }
      function movableIndices(pIdx, d) {
        if (d === null) return [];
        const out = [];
        for (let i = 0; i < 4; i++) {
          const st = state.tokens[pIdx][i];
          if (st === -1 && d === 6) out.push(i);
          else if (st >= 0 && st + d <= 56) out.push(i);
        }
        return out;
      }
      function scoreMove(pIdx, ti, d) {
        const st = state.tokens[pIdx][ti], nxt = st === -1 ? 0 : st + d;
        let sc = nxt + (st === -1 ? 34 : 0) + (nxt === 56 ? 120 : 0);
        if (nxt < 51) {
          const abs = (START_OFFSET[pIdx] + nxt) % 52;
          if (!SAFE_CELLS.has(abs)) {
            for (let op = 0; op < nPlayers; op++) if (op !== pIdx) {
              for (const ost of state.tokens[op]) if (ost >= 0 && ost < 51 && (START_OFFSET[op] + ost) % 52 === abs) sc += 70;
            }
          } else sc += 14;
        }
        return sc;
      }
      function nextTurn(bonus) {
        if (!bonus) state.turn = (state.turn + 1) % nPlayers;
        state.rolled = false;
      }

      function triggerRoll() {
        if (!isMyTurn() || state.rolled) return;
        const d = 1 + Math.floor(Math.random() * 6);
        if (ctx.mode === "p2p") { ctx.sendAction({ type: "roll", dice: d }); if (ctx.isHost) doRoll(d); }
        else doRoll(d);
      }
      rollBtn.onclick = triggerRoll;

      async function doRoll(forcedDice = null) {
        if (rolling || moving || state.rolled || state.winner !== null) return;
        rolling = true;
        const d = forcedDice || (1 + Math.floor(Math.random() * 6));
        ArcadeAudio.dice();
        render(true);
        await sleep(420);
        if (destroyed) return;
        rolling = false;
        state.dice = d; state.rolled = true;
        const mv = movableIndices(state.turn, d);
        if (!mv.length) {
          state.note = `Dapat ${d}, tidak ada bidak yang bisa jalan.`;
          render();
          await sleep(520);
          nextTurn(false);
        } else {
          state.note = `Dapat ${d}! Pilih bidak yang memantul.`;
          if (mv.length === 1 && !ctx.players[state.turn].isBot && isMyTurn()) {
            render();
            if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
            await sleep(300);
            if (!destroyed && state.rolled && state.dice === d) doMove(mv[0]);
            return;
          }
        }
        render();
        if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
        maybeAi();
      }

      async function doMove(tokenIdx) {
        if (!state.rolled || moving || state.winner !== null) return;
        const pIdx = state.turn, d = state.dice, cur = state.tokens[pIdx][tokenIdx];
        if (!movableIndices(pIdx, d).includes(tokenIdx)) return;
        moving = true;

        if (cur === -1) {
          state.tokens[pIdx][tokenIdx] = 0;
          ArcadeAudio.move();
          renderTokens(pIdx, tokenIdx, true);
          await sleep(220);
        } else {
          for (let step = 0; step < d; step++) {
            state.tokens[pIdx][tokenIdx] += 1;
            ArcadeAudio.click();
            renderTokens(pIdx, tokenIdx, true);
            await sleep(170);
            if (destroyed) return;
          }
        }

        const next = state.tokens[pIdx][tokenIdx];
        let captured = false, finished = next === 56;
        if (next < 51) {
          const abs = (START_OFFSET[pIdx] + next) % 52;
          if (!SAFE_CELLS.has(abs)) {
            for (let op = 0; op < nPlayers; op++) if (op !== pIdx) {
              for (let oi = 0; oi < 4; oi++) {
                const ost = state.tokens[op][oi];
                if (ost >= 0 && ost < 51 && (START_OFFSET[op] + ost) % 52 === abs) {
                  state.tokens[op][oi] = -1; captured = true;
                }
              }
            }
          }
        }

        if (captured) { ArcadeAudio.capture(); state.note = `💥 Makan bidak lawan! Bonus lempar!`; }
        else if (finished) { ArcadeAudio.ladder(); state.note = `🎯 Masuk Finish! Bonus lempar!`; }
        else state.note = `${ctx.players[pIdx].displayName} maju +${d}.`;

        if (state.tokens[pIdx].every((x) => x === 56)) {
          state.winner = pIdx; state.note = `🏆 ${ctx.players[pIdx].displayName} JUARA LUDO!`; ArcadeAudio.win();
        } else {
          const bonus = d === 6 || captured || finished;
          nextTurn(bonus);
          if (bonus && d === 6 && !captured && !finished) state.note += " Angka 6, lempar lagi!";
        }
        moving = false;
        render();
        if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
        maybeAi();
      }

      function maybeAi() {
        clearTimeout(aiTimer);
        if (destroyed || state.winner !== null || ctx.mode === "p2p") return;
        if (!ctx.players[state.turn].isBot) return;
        aiTimer = setTimeout(() => {
          if (destroyed || state.winner !== null || rolling || moving) return;
          if (!state.rolled) doRoll();
          else {
            const mv = movableIndices(state.turn, state.dice);
            if (mv.length) {
              mv.sort((a, b) => scoreMove(state.turn, b, state.dice) - scoreMove(state.turn, a, state.dice));
              doMove(mv[0]);
            }
          }
        }, 560);
      }

      function renderTokens(hopP = -1, hopT = -1, hopping = false) {
        const movable = (state.rolled && isMyTurn() && !rolling && !moving) ? new Set(movableIndices(state.turn, state.dice)) : new Set();
        const stackCount = new Map();
        tokensLayer.innerHTML = "";
        for (let p = 0; p < nPlayers; p++) {
          for (let ti = 0; ti < 4; ti++) {
            const pos = cellCenterPct(p, state.tokens[p][ti], ti);
            const k = `${Math.round(pos.x)},${Math.round(pos.y)}`;
            const idx = stackCount.get(k) || 0;
            stackCount.set(k, idx + 1);
            const ox = idx ? (idx % 2 === 1 ? 1.6 : -1.6) : 0;
            const oy = idx >= 2 ? -1.4 : 0;
            const pin = document.createElement("div");
            pin.className = "lk-pin";
            if (p === state.turn && movable.has(ti)) pin.classList.add("movable");
            if (hopping && p === hopP && ti === hopT) pin.classList.add("hop");
            pin.style.left = `${pos.x + ox}%`;
            pin.style.top = `${pos.y + oy}%`;
            pin.style.zIndex = (p === state.turn && movable.has(ti)) ? "14" : String(6 + idx);
            pin.innerHTML = pinSvg(COLORS[p], COLOR_DARK[p], ti + 1);
            pin.onclick = () => {
              if (!isMyTurn() || !state.rolled || p !== state.turn || !movable.has(ti)) return;
              if (ctx.mode === "p2p") { ctx.sendAction({ type: "move", tokenIdx: ti }); if (ctx.isHost) doMove(ti); }
              else doMove(ti);
            };
            tokensLayer.appendChild(pin);
          }
        }
      }

      function render(isRolling = false) {
        renderTokens();
        const curPlayer = ctx.players[state.turn];
        const col = COLORS[state.turn];
        dicePanel.style.setProperty("--dp-col", col);
        turnAvatar.style.borderColor = col;
        turnAvatar.style.background = COLOR_DARK[state.turn];
        const init = (curPlayer.displayName || "P")[0].toUpperCase();
        turnAvatar.innerHTML = curPlayer.avatarUrl
          ? `<img src="${ctx.escapeHtml(curPlayer.avatarUrl)}" alt="" onerror="this.remove();this.parentNode.textContent='${ctx.escapeHtml(init)}'" />`
          : ctx.escapeHtml(init);
        turnLabel.textContent = curPlayer.displayName;
        turnLabel.style.color = col;
        turnSub.textContent = isRolling
          ? T(`Memutar dadu... (${cName(state.turn)})`, `Rolling dice... (${cName(state.turn)})`)
          : state.winner !== null
            ? T(`Selesai • ${cName(state.turn)}`, `Finished • ${cName(state.turn)}`)
            : (curPlayer.isBot ? `Bot AI • ${cName(state.turn)}` : (state.rolled ? T(`Pilih bidak (${cName(state.turn)})`, `Pick a pin (${cName(state.turn)})`) : T(`Giliran putar • ${cName(state.turn)}`, `Tap to roll • ${cName(state.turn)}`)));

        diceSlot.innerHTML = "";
        const dEl = makeDiceEl(state.dice || 6, triggerRoll);
        if (isRolling) dEl.classList.add("rolling");
        diceSlot.appendChild(dEl);
        rollBtn.textContent = T("🎲 Putar", "🎲 Roll");
        rollBtn.disabled = !isMyTurn() || state.rolled;
        const scores = state.tokens.map((arr) => arr.filter((x) => x === 56).length);
        ctx.updateScores(scores, state.winner !== null ? -1 : state.turn);
        ctx.setStatus(state.winner !== null ? state.note : `${T("Giliran", "Turn:")} ${curPlayer.displayName} (${cName(state.turn)}) • ${state.note}`);
        ctx.setSideInfo(ctx.players.map((p, i) => `
          <div style="display:flex;align-items:center;gap:7px;margin-bottom:6px;">
            <span style="width:12px;height:12px;border-radius:50%;background:${COLORS[i]};display:inline-block;"></span>
            <b>${ctx.escapeHtml(p.displayName)}</b> — ${scores[i]}/4 Finish
          </div>`).join(""));
      }

      render();
      maybeAi();

      return {
        destroy() { destroyed = true; clearTimeout(aiTimer); },
        restart() {
          state = { tokens: Array.from({ length: nPlayers }, () => [-1, -1, -1, -1]), turn: 0, dice: 6, rolled: false, winner: null, note: "Ketuk dadu untuk mulai!" };
          rolling = false; moving = false;
          if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
          render(); maybeAi();
        },
        handleAction(data, fromIdx) {
          if (!data || !ctx.isHost || fromIdx !== state.turn) return;
          if (data.type === "roll") doRoll(data.dice);
          if (data.type === "move") doMove(data.tokenIdx);
        },
        applyState(ns) { if (!ns || !ns.tokens) return; state = ns; rolling = false; moving = false; render(); },
      };
    },
  };
})();
