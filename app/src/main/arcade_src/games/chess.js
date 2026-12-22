(function () {
  window.ArcadeGames = window.ArcadeGames || {};

  // Clean classic Chess.com / Cburnett-style vector SVG silhouettes
  function pieceSvg(code) {
    if (!code) return "";
    const isW = code[0] === "w";
    const fill = isW ? "#ffffff" : "#222429";
    const stroke = isW ? "#222429" : "#111216";
    const detail = isW ? "#222429" : "#e5e7eb";
    const tp = code[1];
    const body = {
      K: `<path d="M22.5 11.63V6M20 8h5" stroke="${stroke}" stroke-width="2" stroke-linecap="round"/><path d="M22.5 25s4.5-7.5 3-10.5c0 0-1-2.5-3-2.5s-3 2.5-3 2.5c-1.5 3 3 10.5 3 10.5" fill="${fill}" stroke="${stroke}" stroke-width="1.6"/><path d="M12.5 37c5.5 3.5 14.5 3.5 20 0v-7s9-4.5 6-10.5c-4-6.5-13.5-3.5-16 4V27v-3.5c-2.5-7.5-12-10.5-16-4-3 6 6 10.5 6 10.5v7z" fill="${fill}" stroke="${stroke}" stroke-width="1.6" stroke-linejoin="round"/><path d="M12.5 30c5.5-3 14.5-3 20 0M12.5 33.5c5.5-3 14.5-3 20 0M12.5 37c5.5-3 14.5-3 20 0" fill="none" stroke="${detail}" stroke-width="1.3"/>`,
      Q: `<path d="M9 26c8.5-1.5 21-1.5 27 0l2.5-12.5L31 25l-.3-14.1-5.2 13.6-3-14.5-3 14.5-5.2-13.6L14 25 6.5 13.5 9 26z" fill="${fill}" stroke="${stroke}" stroke-width="1.5" stroke-linejoin="round"/><path d="M9 26c0 2 1.5 2 2.5 4 1 1.5 1 1 .5 3.5-1.5 1-1.5 2.5-1.5 2.5-1.5 1.5.5 2.5.5 2.5 6.5 1 16.5 1 23 0 0 0 1.5-1 0-2.5 0 0 .5-1.5-1-2.5-.5-2.5-.5-2 .5-3.5 1-2 2.5-2 2.5-4-8.5-1.5-18.5-1.5-27 0z" fill="${fill}" stroke="${stroke}" stroke-width="1.5"/><circle cx="6" cy="12" r="2" fill="${fill}" stroke="${stroke}" stroke-width="1.3"/><circle cx="14" cy="9" r="2" fill="${fill}" stroke="${stroke}" stroke-width="1.3"/><circle cx="22.5" cy="8" r="2" fill="${fill}" stroke="${stroke}" stroke-width="1.3"/><circle cx="31" cy="9" r="2" fill="${fill}" stroke="${stroke}" stroke-width="1.3"/><circle cx="39" cy="12" r="2" fill="${fill}" stroke="${stroke}" stroke-width="1.3"/><path d="M11.5 30c3.5-1 18.5-1 22 0M12 33.5c6-1 15-1 21 0" fill="none" stroke="${detail}" stroke-width="1.2"/>`,
      R: `<path d="M9 39h27v-3H9v3zM12 36v-4h21v4H12zM11 14V9h4v2h5V9h5v2h5V9h4v5" fill="${fill}" stroke="${stroke}" stroke-width="1.5" stroke-linejoin="round"/><path d="M34 14l-3 3H14l-3-3M31 17v12.5H14V17M31 29.5l1.5 2.5h-20l1.5-2.5" fill="${fill}" stroke="${stroke}" stroke-width="1.5" stroke-linejoin="round"/><path d="M11 14h23M14 29.5h17" fill="none" stroke="${detail}" stroke-width="1.2"/>`,
      B: `<path d="M9 36c3.39-.97 10.11.43 13.5-2 3.39 2.43 10.11 1.03 13.5 2 0 0 1.65.54 3 2-.68.97-1.65.99-3 .5-3.39-.97-10.11.46-13.5-1-3.39 1.46-10.11.03-13.5 1-1.35.49-2.32.47-3-.5 1.35-1.94 3-2 3-2z" fill="${fill}" stroke="${stroke}" stroke-width="1.5"/><path d="M15 32c2.5 2.5 12.5 2.5 15 0 .5-1.5 0-2 0-2 0-2.5-2.5-4-2.5-4 5.5-1.5 6-11.5-5-15.5-11 4-10.5 14-5 15.5 0 0-2.5 1.5-2.5 4 0 0-.5.5 0 2z" fill="${fill}" stroke="${stroke}" stroke-width="1.5"/><circle cx="22.5" cy="8" r="2.5" fill="${fill}" stroke="${stroke}" stroke-width="1.5"/><path d="M17.5 26h10M15 30h15M22.5 15.5v5M20 18h5" fill="none" stroke="${detail}" stroke-width="1.4" stroke-linecap="round"/>`,
      N: `<path d="M22 10c10.5 1 16.5 8 16 29H15c0-9 10-6.5 8-21" fill="${fill}" stroke="${stroke}" stroke-width="1.5"/><path d="M24 18c.38 2.91-5.55 7.37-8 9-3 2-2.82 4.34-5 4-1.042-.94 1.41-3.04 0-3-1 0 .19 1.23-1 2-1 0-4.003 1-4-4 0-2 6-12 6-12s1.89-1.9 2-3.5c-.73-.994-.5-2-.5-3 1-1 3 2.5 3 2.5h2s.78-1.992 2.5-3c1 0 1 3 1 3" fill="${fill}" stroke="${stroke}" stroke-width="1.5"/><circle cx="15" cy="14.5" r="1" fill="${detail}"/><path d="M9.5 25.5a.5.5 0 1 1-1 0" fill="${detail}"/>`,
      P: `<path d="M22.5 9c-2.21 0-4 1.79-4 4 0 .89.29 1.71.78 2.38C17.33 16.5 16 18.59 16 21c0 2.03.94 3.84 2.41 5.03-3 1.06-7.41 5.55-7.41 13.47h23c0-7.92-4.41-12.41-7.41-13.47 1.47-1.19 2.41-3 2.41-5.03 0-2.41-1.33-4.5-3.28-5.62.49-.67.78-1.49.78-2.38 0-2.21-1.79-4-4-4z" fill="${fill}" stroke="${stroke}" stroke-width="1.6" stroke-linecap="round"/>`,
    }[tp];
    return `<svg viewBox="0 0 45 45" xmlns="http://www.w3.org/2000/svg">${body}</svg>`;
  }

  const VALS = { P: 1, N: 3, B: 3, R: 5, Q: 9, K: 0 };
  const AI_VALS = { P: 100, N: 320, B: 330, R: 500, Q: 900, K: 20000 };
  const FILES = "abcdefgh";

  function initialBoard() {
    const back = ["R", "N", "B", "Q", "K", "B", "N", "R"];
    const b = Array.from({ length: 8 }, () => Array(8).fill(null));
    for (let c = 0; c < 8; c++) {
      b[0][c] = "b" + back[c]; b[1][c] = "bP";
      b[6][c] = "wP"; b[7][c] = "w" + back[c];
    }
    return b;
  }
  function cloneState(s) {
    return {
      board: s.board.map((r) => r.slice()), turn: s.turn,
      castling: { ...s.castling }, ep: s.ep ? [...s.ep] : null,
      lastMove: s.lastMove ? [...s.lastMove] : null,
      winner: s.winner, reason: s.reason, history: s.history.slice(),
      capturedW: s.capturedW.slice(), capturedB: s.capturedB.slice(),
    };
  }
  const inBounds = (r, c) => r >= 0 && r < 8 && c >= 0 && c < 8;
  const colorOf = (p) => (p ? p[0] : null);
  const typeOf = (p) => (p ? p[1] : null);

  function findKing(board, col) {
    const t = col + "K";
    for (let r = 0; r < 8; r++) for (let c = 0; c < 8; c++) if (board[r][c] === t) return [r, c];
    return null;
  }
  function isAttacked(board, tr, tc, byCol) {
    const pDir = byCol === "w" ? 1 : -1;
    for (const dc of [-1, 1]) {
      const r = tr + pDir, c = tc + dc;
      if (inBounds(r, c) && board[r][c] === byCol + "P") return true;
    }
    for (const [dr, dc] of [[-2,-1],[-2,1],[-1,-2],[-1,2],[1,-2],[1,2],[2,-1],[2,1]]) {
      const r = tr + dr, c = tc + dc;
      if (inBounds(r, c) && board[r][c] === byCol + "N") return true;
    }
    for (let dr = -1; dr <= 1; dr++) for (let dc = -1; dc <= 1; dc++) {
      if (!dr && !dc) continue;
      const r = tr + dr, c = tc + dc;
      if (inBounds(r, c) && board[r][c] === byCol + "K") return true;
    }
    for (const [dr, dc] of [[-1,-1],[-1,1],[1,-1],[1,1]]) {
      let r = tr + dr, c = tc + dc;
      while (inBounds(r, c)) {
        const p = board[r][c];
        if (p) { if (colorOf(p) === byCol && (typeOf(p) === "B" || typeOf(p) === "Q")) return true; break; }
        r += dr; c += dc;
      }
    }
    for (const [dr, dc] of [[-1,0],[1,0],[0,-1],[0,1]]) {
      let r = tr + dr, c = tc + dc;
      while (inBounds(r, c)) {
        const p = board[r][c];
        if (p) { if (colorOf(p) === byCol && (typeOf(p) === "R" || typeOf(p) === "Q")) return true; break; }
        r += dr; c += dc;
      }
    }
    return false;
  }
  const inCheck = (board, col) => { const k = findKing(board, col); return k ? isAttacked(board, k[0], k[1], col === "w" ? "b" : "w") : false; };

  function applyMoveRaw(s, m) {
    const ns = cloneState(s);
    const b = ns.board;
    const p = b[m.fr][m.fc];
    const col = colorOf(p), tp = typeOf(p);
    const captured = b[m.tr][m.tc] || (m.ep ? (col === "w" ? "bP" : "wP") : null);
    b[m.fr][m.fc] = null;
    if (m.ep) b[m.fr][m.tc] = null;
    b[m.tr][m.tc] = m.promo ? col + m.promo : p;
    if (m.castle === "K") { b[m.fr][5] = b[m.fr][7]; b[m.fr][7] = null; }
    else if (m.castle === "Q") { b[m.fr][3] = b[m.fr][0]; b[m.fr][0] = null; }
    if (captured) { if (colorOf(captured) === "w") ns.capturedW.push(captured); else ns.capturedB.push(captured); }
    if (tp === "K") { ns.castling[col + "K"] = false; ns.castling[col + "Q"] = false; }
    if ((m.fr === 7 && m.fc === 0) || (m.tr === 7 && m.tc === 0)) ns.castling.wQ = false;
    if ((m.fr === 7 && m.fc === 7) || (m.tr === 7 && m.tc === 7)) ns.castling.wK = false;
    if ((m.fr === 0 && m.fc === 0) || (m.tr === 0 && m.tc === 0)) ns.castling.bQ = false;
    if ((m.fr === 0 && m.fc === 7) || (m.tr === 0 && m.tc === 7)) ns.castling.bK = false;
    ns.ep = (tp === "P" && Math.abs(m.tr - m.fr) === 2) ? [(m.fr + m.tr) / 2, m.fc] : null;
    ns.turn = col === "w" ? "b" : "w";
    ns.lastMove = [m.fr, m.fc, m.tr, m.tc];
    const san = m.castle === "K" ? "O-O" : m.castle === "Q" ? "O-O-O" :
      `${tp === "P" ? (captured ? FILES[m.fc] : "") : tp}${captured ? "x" : ""}${FILES[m.tc]}${8 - m.tr}${m.promo ? "=" + m.promo : ""}`;
    ns.history.push(san);
    return { ns, captured, movedPiece: p };
  }

  function legalMoves(s, col = s.turn) {
    const b = s.board, moves = [], opp = col === "w" ? "b" : "w";
    const push = (m) => { if (!inCheck(applyMoveRaw(s, m).ns.board, col)) moves.push(m); };
    for (let r = 0; r < 8; r++) for (let c = 0; c < 8; c++) {
      const p = b[r][c]; if (!p || colorOf(p) !== col) continue;
      const tp = typeOf(p);
      if (tp === "P") {
        const dir = col === "w" ? -1 : 1, sr = col === "w" ? 6 : 1, pr = col === "w" ? 0 : 7, r1 = r + dir;
        if (inBounds(r1, c) && !b[r1][c]) {
          push(r1 === pr ? { fr: r, fc: c, tr: r1, tc: c, promo: "Q" } : { fr: r, fc: c, tr: r1, tc: c });
          const r2 = r + dir * 2;
          if (r === sr && !b[r2][c]) push({ fr: r, fc: c, tr: r2, tc: c });
        }
        for (const dc of [-1, 1]) {
          const nc = c + dc; if (!inBounds(r1, nc)) continue;
          if (b[r1][nc] && colorOf(b[r1][nc]) === opp) push(r1 === pr ? { fr: r, fc: c, tr: r1, tc: nc, promo: "Q" } : { fr: r, fc: c, tr: r1, tc: nc });
          else if (s.ep && s.ep[0] === r1 && s.ep[1] === nc) push({ fr: r, fc: c, tr: r1, tc: nc, ep: true });
        }
      } else if (tp === "N") {
        for (const [dr, dc] of [[-2,-1],[-2,1],[-1,-2],[-1,2],[1,-2],[1,2],[2,-1],[2,1]]) {
          const nr = r + dr, nc = c + dc;
          if (inBounds(nr, nc) && colorOf(b[nr][nc]) !== col) push({ fr: r, fc: c, tr: nr, tc: nc });
        }
      } else if (tp === "B" || tp === "R" || tp === "Q") {
        const dirs = tp === "B" ? [[-1,-1],[-1,1],[1,-1],[1,1]] : tp === "R" ? [[-1,0],[1,0],[0,-1],[0,1]] : [[-1,-1],[-1,1],[1,-1],[1,1],[-1,0],[1,0],[0,-1],[0,1]];
        for (const [dr, dc] of dirs) {
          let nr = r + dr, nc = c + dc;
          while (inBounds(nr, nc)) {
            if (!b[nr][nc]) push({ fr: r, fc: c, tr: nr, tc: nc });
            else { if (colorOf(b[nr][nc]) === opp) push({ fr: r, fc: c, tr: nr, tc: nc }); break; }
            nr += dr; nc += dc;
          }
        }
      } else if (tp === "K") {
        for (let dr = -1; dr <= 1; dr++) for (let dc = -1; dc <= 1; dc++) {
          if (!dr && !dc) continue;
          const nr = r + dr, nc = c + dc;
          if (inBounds(nr, nc) && colorOf(b[nr][nc]) !== col) push({ fr: r, fc: c, tr: nr, tc: nc });
        }
        const kr = col === "w" ? 7 : 0;
        if (r === kr && c === 4 && !inCheck(b, col)) {
          if (s.castling[col + "K"] && !b[kr][5] && !b[kr][6] && b[kr][7] === col + "R" && !isAttacked(b, kr, 5, opp) && !isAttacked(b, kr, 6, opp)) push({ fr: kr, fc: 4, tr: kr, tc: 6, castle: "K" });
          if (s.castling[col + "Q"] && !b[kr][1] && !b[kr][2] && !b[kr][3] && b[kr][0] === col + "R" && !isAttacked(b, kr, 3, opp) && !isAttacked(b, kr, 2, opp)) push({ fr: kr, fc: 4, tr: kr, tc: 2, castle: "Q" });
        }
      }
    }
    return moves;
  }

  function evaluate(board) {
    let sc = 0;
    for (let r = 0; r < 8; r++) for (let c = 0; c < 8; c++) {
      const p = board[r][c]; if (!p) continue;
      const center = (3.5 - Math.abs(r - 3.5)) + (3.5 - Math.abs(c - 3.5));
      const v = AI_VALS[typeOf(p)] + (typeOf(p) === "P" ? (colorOf(p) === "w" ? (6 - r) * 10 : (r - 1) * 10) : center * 4);
      sc += colorOf(p) === "w" ? v : -v;
    }
    return sc;
  }
  function pickAiMove(s, diff) {
    const ms = legalMoves(s, s.turn); if (!ms.length) return null;
    if (diff === "easy" && Math.random() < 0.45) return ms[Math.floor(Math.random() * ms.length)];
    const depth = diff === "hard" ? 3 : 2, isMax = s.turn === "w";
    ms.sort((a, b) => (s.board[b.tr][b.tc] ? 1 : 0) - (s.board[a.tr][a.tc] ? 1 : 0));
    function mm(st, d, a, b, mx) {
      if (d === 0) return evaluate(st.board);
      const list = legalMoves(st, st.turn);
      if (!list.length) return inCheck(st.board, st.turn) ? (mx ? -99999 - d : 99999 + d) : 0;
      let best = mx ? -Infinity : Infinity;
      for (const m of list) {
        const v = mm(applyMoveRaw(st, m).ns, d - 1, a, b, !mx);
        if (mx) { best = Math.max(best, v); a = Math.max(a, v); } else { best = Math.min(best, v); b = Math.min(b, v); }
        if (b <= a) break;
      }
      return best;
    }
    let bestV = isMax ? -Infinity : Infinity, best = [];
    for (const m of ms) {
      const v = mm(applyMoveRaw(s, m).ns, depth - 1, -Infinity, Infinity, !isMax);
      if (isMax ? v > bestV : v < bestV) { bestV = v; best = [m]; } else if (v === bestV) best.push(m);
    }
    return best[Math.floor(Math.random() * best.length)];
  }

  const T = (id, en) => (window.ArcadeI18n ? ArcadeI18n.t(id, en) : id);

  window.ArcadeGames.chess = {
    id: "chess",
    name: "Catur",
    getName: () => T("Catur", "Chess"),
    icon: "♟️",
    color: "#769656",
    minPlayers: 2,
    maxPlayers: 2,
    supportsSolo: true,
    desc: "Tampilan klasik ala Chess.com: bidak vektor SVG, drag & drop, rokade, en passant, promosi pion & AI!",
    getDesc: () => T(
      "Tampilan klasik ala Chess.com: bidak vektor SVG, drag & drop, rokade, en passant, promosi pion & AI!",
      "Classic Chess.com style: crisp SVG pieces, drag & drop, castling, en passant, promotion & AI!"
    ),
    mount(ctx) {
      let state = {
        board: initialBoard(), turn: "w",
        castling: { wK: true, wQ: true, bK: true, bQ: true },
        ep: null, lastMove: null, winner: null, reason: "", history: [],
        capturedW: [], capturedB: [],
      };
      let selected = null, cachedLegal = legalMoves(state), aiTimer = null, destroyed = false;
      let dragInfo = null, pendingPromo = null;

      ctx.boardHost.innerHTML = "";
      const wrap = document.createElement("div"); wrap.className = "cc-wrap";
      const topBar = document.createElement("div"); topBar.className = "cc-bar";
      const boardEl = document.createElement("div"); boardEl.className = "cc-board";
      const botBar = document.createElement("div"); botBar.className = "cc-bar";
      wrap.append(topBar, boardEl, botBar);
      ctx.boardHost.appendChild(wrap);

      const flip = () => ctx.mode === "p2p" && ctx.myIndex === 1;
      function canControlTurn() {
        if (state.winner !== null || pendingPromo) return false;
        const idx = state.turn === "w" ? 0 : 1;
        if (ctx.mode === "p2p") return ctx.myIndex === idx;
        if (ctx.mode === "solo") return !ctx.players[idx].isBot;
        return true;
      }

      function animateSlide(m, pieceCode) {
        const isF = flip();
        const vr1 = isF ? 7 - m.fr : m.fr, vc1 = isF ? 7 - m.fc : m.fc;
        const vr2 = isF ? 7 - m.tr : m.tr, vc2 = isF ? 7 - m.tc : m.tc;
        const g = document.createElement("div");
        g.className = "cc-slide-ghost";
        g.style.left = `${vc1 * 12.5}%`;
        g.style.top = `${vr1 * 12.5}%`;
        g.innerHTML = pieceSvg(pieceCode);
        boardEl.appendChild(g);
        requestAnimationFrame(() => {
          g.style.left = `${vc2 * 12.5}%`;
          g.style.top = `${vr2 * 12.5}%`;
        });
        setTimeout(() => g.remove(), 210);
      }

      function finalizeTurn() {
        cachedLegal = legalMoves(state);
        const chk = inCheck(state.board, state.turn);
        if (!cachedLegal.length) {
          if (chk) { state.winner = state.turn === "w" ? 1 : 0; state.reason = "Skakmat!"; ArcadeAudio.win(); }
          else { state.winner = -1; state.reason = "Seri (Stalemate)"; }
        }
        render();
        if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
        maybeAi();
      }

      function commitMove(m, fromRemote = false) {
        const moving = state.board[m.fr][m.fc];
        const { ns, captured } = applyMoveRaw(state, m);
        state = ns; selected = null;
        if (captured) ArcadeAudio.capture(); else ArcadeAudio.move();
        if (!fromRemote && ctx.mode === "p2p") {
          ctx.sendAction({ type: "move", move: m });
          if (!ctx.isHost) { cachedLegal = legalMoves(state); render(); if (moving) animateSlide(m, moving); return; }
        }
        finalizeTurn();
        if (moving) animateSlide(m, moving);
      }

      function maybeAi() {
        clearTimeout(aiTimer);
        if (destroyed || state.winner !== null || ctx.mode === "p2p") return;
        const idx = state.turn === "w" ? 0 : 1;
        if (ctx.players[idx] && ctx.players[idx].isBot) {
          aiTimer = setTimeout(() => {
            if (destroyed || state.winner !== null) return;
            const m = pickAiMove(state, ctx.difficulty || "medium");
            if (m) commitMove(m, false);
          }, 420);
        }
      }

      function showPromo(moveTemplate) {
        pendingPromo = moveTemplate;
        const col = state.turn;
        const ov = document.createElement("div"); ov.className = "cc-promo";
        const box = document.createElement("div"); box.className = "cc-promo-box";
        ["Q", "R", "B", "N"].forEach((tp) => {
          const btn = document.createElement("button");
          btn.className = "cc-promo-btn";
          btn.innerHTML = pieceSvg(col + tp);
          btn.onclick = () => {
            ov.remove(); pendingPromo = null;
            commitMove({ ...moveTemplate, promo: tp }, false);
          };
          box.appendChild(btn);
        });
        ov.appendChild(box);
        boardEl.appendChild(ov);
      }

      function matScore(arr) { return arr.reduce((a, p) => a + (VALS[typeOf(p)] || 0), 0); }

      function renderBars() {
        const wAdv = matScore(state.capturedB) - matScore(state.capturedW);
        const topCol = flip() ? "w" : "b";
        const botCol = flip() ? "b" : "w";
        const fill = (el, col) => {
          const pIdx = col === "w" ? 0 : 1;
          const cap = col === "w" ? state.capturedB : state.capturedW;
          const adv = col === "w" ? wAdv : -wAdv;
          el.innerHTML = `
            <div style="display:flex;align-items:center;gap:7px;">
              ${ctx.makeAvatarHtml(ctx.players[pIdx], "sm")}
              <b>${ctx.escapeHtml(ctx.players[pIdx].displayName)}</b>
            </div>
            <div style="display:flex;align-items:center;gap:4px;">
              <div class="cc-captured">${cap.map(pieceSvg).join("")}</div>
              ${adv > 0 ? `<span style="color:#81b64c;font-weight:900;">+${adv}</span>` : ""}
            </div>`;
        };
        fill(topBar, topCol);
        fill(botBar, botCol);
      }

      function render() {
        const isF = flip();
        const turnIdx = state.turn === "w" ? 0 : 1;
        const chk = inCheck(state.board, state.turn);
        const kingPos = chk ? findKing(state.board, state.turn) : null;
        const selMoves = selected ? cachedLegal.filter((m) => m.fr === selected[0] && m.fc === selected[1]) : [];

        boardEl.innerHTML = "";
        for (let vi = 0; vi < 8; vi++) for (let vj = 0; vj < 8; vj++) {
          const r = isF ? 7 - vi : vi, c = isF ? 7 - vj : vj;
          const sq = document.createElement("div");
          sq.className = "cc-sq " + ((r + c) % 2 === 0 ? "light" : "dark");
          if (selected && selected[0] === r && selected[1] === c) sq.classList.add("selected");
          if (state.lastMove && ((state.lastMove[0] === r && state.lastMove[1] === c) || (state.lastMove[2] === r && state.lastMove[3] === c))) sq.classList.add("last");
          if (kingPos && kingPos[0] === r && kingPos[1] === c) sq.classList.add("check");

          if (vj === 0) { const rk = document.createElement("span"); rk.className = "cc-coord rank"; rk.textContent = String(8 - r); sq.appendChild(rk); }
          if (vi === 7) { const fl = document.createElement("span"); fl.className = "cc-coord file"; fl.textContent = FILES[c]; sq.appendChild(fl); }

          const p = state.board[r][c];
          if (p) {
            const pWrap = document.createElement("div");
            pWrap.className = "cc-piece";
            pWrap.innerHTML = pieceSvg(p);
            sq.appendChild(pWrap);
          }
          const lm = selMoves.find((m) => m.tr === r && m.tc === c);
          if (lm) {
            const ind = document.createElement("div");
            ind.className = (state.board[r][c] || lm.ep) ? "cc-ring" : "cc-dot";
            sq.appendChild(ind);
          }

          sq.addEventListener("pointerdown", (e) => onPointerDown(e, r, c));
          boardEl.appendChild(sq);
        }

        renderBars();
        ctx.updateScores([state.winner === 0 ? 1 : 0, state.winner === 1 ? 1 : 0], state.winner !== null ? -1 : turnIdx);
        if (state.winner === -1) ctx.setStatus(`🤝 ${T("Seri (Stalemate)", "Draw (Stalemate)")}`);
        else if (state.winner !== null) ctx.setStatus(`🏆 ${ctx.players[state.winner].displayName} ${T("MENANG — Skakmat!", "WINS — Checkmate!")}`);
        else ctx.setStatus(`${chk ? T("⚠️ SKAK! ", "⚠️ CHECK! ") : ""}${T("Giliran", "Turn:")} ${ctx.players[turnIdx].displayName} (${state.turn === "w" ? T("Putih", "White") : T("Hitam", "Black")})`);
        ctx.setSideInfo(`
          <div style="font-size:11.5px;color:var(--muted);margin-bottom:6px;">${T("Ketuk atau <b>seret (drag)</b> bidak untuk melangkah.", "Tap or <b>drag</b> a piece to move.")}</div>
          <div class="field-label">${T("Notasi Langkah", "Move History")} (${state.history.length})</div>
          <div class="chess-moves">${state.history.map((h, i) => (i % 2 === 0 ? `<span style="color:#94a3b8;">${Math.floor(i / 2) + 1}.</span> ` : "") + h).join("  ") || T("Belum ada langkah.", "No moves yet.")}</div>
        `);
      }

      function tryExecuteMove(fr, fc, tr, tc) {
        const match = cachedLegal.find((m) => m.fr === fr && m.fc === fc && m.tr === tr && m.tc === tc);
        if (!match) return false;
        if (match.promo) showPromo(match);
        else commitMove(match, false);
        return true;
      }

      function squareAtClient(cx, cy) {
        const rect = boardEl.getBoundingClientRect();
        const vj = Math.floor(((cx - rect.left) / rect.width) * 8);
        const vi = Math.floor(((cy - rect.top) / rect.height) * 8);
        if (vi < 0 || vi > 7 || vj < 0 || vj > 7) return null;
        return flip() ? [7 - vi, 7 - vj] : [vi, vj];
      }

      function onPointerDown(e, r, c) {
        if (!canControlTurn()) return;
        const p = state.board[r][c];
        if (selected && tryExecuteMove(selected[0], selected[1], r, c)) return;
        if (p && colorOf(p) === state.turn) {
          selected = [r, c];
          ArcadeAudio.click();
          render();
          // Start drag ghost
          const ghost = document.createElement("div");
          ghost.className = "cc-drag-ghost";
          ghost.innerHTML = pieceSvg(p);
          ghost.style.left = `${e.clientX}px`;
          ghost.style.top = `${e.clientY}px`;
          document.body.appendChild(ghost);
          dragInfo = { fr: r, fc: c, ghost, sx: e.clientX, sy: e.clientY };
        } else {
          selected = null;
          render();
        }
      }

      function onWinMove(e) {
        if (!dragInfo) return;
        dragInfo.ghost.style.left = `${e.clientX}px`;
        dragInfo.ghost.style.top = `${e.clientY}px`;
      }
      function onWinUp(e) {
        if (!dragInfo) return;
        const info = dragInfo; dragInfo = null;
        info.ghost.remove();
        const movedDist = Math.hypot(e.clientX - info.sx, e.clientY - info.sy);
        if (movedDist > 12) {
          const sq = squareAtClient(e.clientX, e.clientY);
          if (sq) tryExecuteMove(info.fr, info.fc, sq[0], sq[1]);
        }
      }
      window.addEventListener("pointermove", onWinMove);
      window.addEventListener("pointerup", onWinUp);

      render();
      maybeAi();

      return {
        destroy() {
          destroyed = true; clearTimeout(aiTimer);
          if (dragInfo) dragInfo.ghost.remove();
          window.removeEventListener("pointermove", onWinMove);
          window.removeEventListener("pointerup", onWinUp);
        },
        restart() {
          state = {
            board: initialBoard(), turn: "w",
            castling: { wK: true, wQ: true, bK: true, bQ: true },
            ep: null, lastMove: null, winner: null, reason: "", history: [],
            capturedW: [], capturedB: [],
          };
          selected = null; pendingPromo = null; cachedLegal = legalMoves(state);
          if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
          render(); maybeAi();
        },
        handleAction(data, fromIdx) {
          if (!data || data.type !== "move") return;
          if (ctx.mode === "p2p" && ctx.isHost && fromIdx !== (state.turn === "w" ? 0 : 1)) return;
          const m = data.move;
          const valid = legalMoves(state).find((x) => x.fr === m.fr && x.fc === m.fc && x.tr === m.tr && x.tc === m.tc);
          if (valid) {
            const finalMove = valid.promo ? { ...valid, promo: m.promo || "Q" } : valid;
            const mv = state.board[finalMove.fr][finalMove.fc];
            const { ns, captured } = applyMoveRaw(state, finalMove);
            state = ns; selected = null;
            if (captured) ArcadeAudio.capture(); else ArcadeAudio.move();
            finalizeTurn();
            if (mv) animateSlide(finalMove, mv);
          }
        },
        applyState(ns) {
          if (!ns || !ns.board) return;
          state = cloneState(ns); selected = null; cachedLegal = legalMoves(state); render();
        },
      };
    },
  };
})();
