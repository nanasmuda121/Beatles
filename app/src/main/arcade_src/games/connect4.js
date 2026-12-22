(function () {
  window.ArcadeGames = window.ArcadeGames || {};

  const ROWS = 6, COLS = 7;

  function findWin(board) {
    const dirs = [[0,1],[1,0],[1,1],[1,-1]];
    for (let r = 0; r < ROWS; r++) for (let c = 0; c < COLS; c++) {
      const p = board[r][c]; if (p === -1) continue;
      for (const [dr, dc] of dirs) {
        const cells = [[r, c]];
        for (let k = 1; k < 4; k++) {
          const nr = r + dr * k, nc = c + dc * k;
          if (nr < 0 || nr >= ROWS || nc < 0 || nc >= COLS || board[nr][nc] !== p) break;
          cells.push([nr, nc]);
        }
        if (cells.length === 4) return { winner: p, cells };
      }
    }
    return null;
  }
  function dropRow(board, col) {
    for (let r = ROWS - 1; r >= 0; r--) if (board[r][col] === -1) return r;
    return -1;
  }
  function pickAiCol(board, me, diff) {
    const opp = 1 - me, valid = [];
    for (let c = 0; c < COLS; c++) if (dropRow(board, c) >= 0) valid.push(c);
    if (!valid.length) return -1;
    for (const c of valid) { const r = dropRow(board, c); board[r][c] = me; const w = findWin(board); board[r][c] = -1; if (w) return c; }
    if (diff !== "easy") for (const c of valid) { const r = dropRow(board, c); board[r][c] = opp; const w = findWin(board); board[r][c] = -1; if (w) return c; }
    valid.sort((a, b) => Math.abs(a - 3) - Math.abs(b - 3) + (Math.random() - 0.5) * (diff === "easy" ? 4 : 1.1));
    return valid[0];
  }

  function spawnConfetti(container) {
    const layer = document.createElement("div"); layer.className = "confetti-layer";
    const cols = ["#facc15","#f43f5e","#38bdf8","#22c55e","#a855f7","#ffffff"];
    for (let i = 0; i < 40; i++) {
      const bit = document.createElement("div");
      bit.className = "confetti-bit";
      bit.style.left = `${Math.random() * 100}%`;
      bit.style.background = cols[i % cols.length];
      bit.style.animationDelay = `${Math.random() * 0.45}s`;
      bit.style.animationDuration = `${1.4 + Math.random() * 1.0}s`;
      layer.appendChild(bit);
    }
    container.appendChild(layer);
    setTimeout(() => layer.remove(), 3000);
  }

  const T = (id, en) => (window.ArcadeI18n ? ArcadeI18n.t(id, en) : id);

  window.ArcadeGames.connect4 = {
    id: "connect4",
    name: "Empat Sekaris",
    getName: () => T("Empat Sekaris", "Connect-4"),
    icon: "🟡",
    color: "#eab308",
    minPlayers: 2,
    maxPlayers: 2,
    supportsSolo: true,
    desc: "Connect-4 7×6 dengan preview koin di atas kolom, gravitasi pantulan realistis, garis kemenangan & konfeti!",
    getDesc: () => T(
      "Connect-4 7×6 dengan preview koin di atas kolom, gravitasi pantulan realistis, garis kemenangan & konfeti!",
      "7×6 Connect-4 with hovering coin preview, bouncy gravity drop, win line & confetti!"
    ),
    mount(ctx) {
      let state = { board: Array.from({ length: ROWS }, () => Array(COLS).fill(-1)), turn: 0, winner: null, winCells: [], last: null };
      let hoverCol = 3, destroyed = false, aiTimer = null, busy = false;

      ctx.boardHost.innerHTML = "";
      const wrap = document.createElement("div"); wrap.className = "c4-wrap";
      const previewRow = document.createElement("div"); previewRow.className = "c4-preview-row";
      const outer = document.createElement("div"); outer.className = "c4-board-outer";
      const el = document.createElement("div"); el.className = "c4-board";
      const stand = document.createElement("div"); stand.className = "c4-stand";
      outer.append(el, stand);
      wrap.append(previewRow, outer);
      ctx.boardHost.appendChild(wrap);

      function isMyTurn() {
        if (state.winner !== null || busy) return false;
        if (ctx.mode === "p2p") return ctx.myIndex === state.turn;
        if (ctx.mode === "solo") return !ctx.players[state.turn].isBot;
        return true;
      }

      function setHover(c) {
        hoverCol = c;
        previewRow.querySelectorAll(".c4-preview-slot").forEach((s, i) => s.classList.toggle("hover", i === c && isMyTurn()));
        el.querySelectorAll(".c4-cell").forEach((cell) => {
          cell.classList.toggle("col-hi", Number(cell.dataset.col) === c && isMyTurn());
        });
      }

      function drop(col) {
        if (state.winner !== null || busy) return;
        const r = dropRow(state.board, col); if (r < 0) return;
        busy = true;
        state.board[r][col] = state.turn;
        state.last = [r, col];
        ArcadeAudio.click();
        const w = findWin(state.board);
        const dropMs = 260 + r * 62;
        setTimeout(() => {
          if (destroyed) return;
          ArcadeAudio.move();
        }, Math.round(dropMs * 0.56));

        render(true);
        setTimeout(() => {
          if (destroyed) return;
          if (w) {
            state.winner = w.winner; state.winCells = w.cells;
            ArcadeAudio.win();
            spawnConfetti(ctx.boardHost);
          } else if (state.board.every((row) => row.every((x) => x !== -1))) {
            state.winner = -1;
          } else {
            state.turn = 1 - state.turn;
          }
          busy = false;
          render(false);
          if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
          maybeAi();
        }, dropMs + 30);
      }

      function maybeAi() {
        clearTimeout(aiTimer);
        if (destroyed || state.winner !== null || ctx.mode === "p2p") return;
        if (!ctx.players[state.turn].isBot) return;
        aiTimer = setTimeout(() => {
          if (!destroyed && state.winner === null && !busy) {
            const c = pickAiCol(state.board, state.turn, ctx.difficulty || "medium");
            if (c >= 0) drop(c);
          }
        }, 420);
      }

      function drawWinLine() {
        const old = outer.querySelector(".c4-win-svg");
        if (old) old.remove();
        if (!state.winCells || state.winCells.length < 4) return;
        const a = state.winCells[0], b = state.winCells[3];
        const x1 = ((a[1] + 0.5) / COLS) * 100, y1 = ((a[0] + 0.5) / ROWS) * 100;
        const x2 = ((b[1] + 0.5) / COLS) * 100, y2 = ((b[0] + 0.5) / ROWS) * 100;
        const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
        svg.setAttribute("viewBox", "0 0 100 100");
        svg.setAttribute("preserveAspectRatio", "none");
        svg.classList.add("c4-win-svg");
        svg.style.height = `${el.offsetHeight}px`;
        svg.innerHTML = `<line x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}" stroke="#ffffff" stroke-width="2.2" stroke-linecap="round" opacity="0.92"/>`;
        outer.appendChild(svg);
      }

      function render(animateLast = false) {
        // Preview hovering coin bar
        previewRow.innerHTML = "";
        for (let c = 0; c < COLS; c++) {
          const slot = document.createElement("div");
          slot.className = "c4-preview-slot" + (c === hoverCol && isMyTurn() ? " hover" : "");
          const coin = document.createElement("div");
          coin.className = `c4-preview-coin p${state.turn}`;
          slot.appendChild(coin);
          slot.onpointerenter = () => setHover(c);
          slot.onclick = () => onColClick(c);
          previewRow.appendChild(slot);
        }

        el.innerHTML = "";
        const winSet = new Set(state.winCells.map(([r, c]) => `${r},${c}`));
        for (let r = 0; r < ROWS; r++) for (let c = 0; c < COLS; c++) {
          const cell = document.createElement("div");
          cell.className = "c4-cell" + (c === hoverCol && isMyTurn() ? " col-hi" : "");
          cell.dataset.col = String(c);
          const v = state.board[r][c];
          if (v === 0 || v === 1) {
            const disc = document.createElement("div");
            disc.className = "c4-disc p" + v;
            if (animateLast && state.last && state.last[0] === r && state.last[1] === c) {
              const distPct = -((r + 1.35) * 114);
              const durSec = (0.26 + r * 0.062).toFixed(3) + "s";
              disc.style.setProperty("--drop-y", `${distPct}%`);
              disc.style.setProperty("--drop-dur", durSec);
              disc.classList.add("falling");
            }
            cell.appendChild(disc);
          }
          if (winSet.has(`${r},${c}`)) cell.classList.add("win");
          cell.onpointerenter = () => setHover(c);
          cell.onclick = () => onColClick(c);
          el.appendChild(cell);
        }
        drawWinLine();

        ctx.updateScores([state.winner === 0 ? 1 : 0, state.winner === 1 ? 1 : 0], state.winner !== null ? -1 : state.turn);
        if (state.winner === -1) ctx.setStatus(`🤝 ${T("Seri — papan penuh!", "Draw — board full!")}`);
        else if (state.winner !== null) ctx.setStatus(`🏆 ${ctx.players[state.winner].displayName} ${T("MENANG Empat Sekaris!", "WINS Connect-4!")}`);
        else ctx.setStatus(`${T("Giliran", "Turn:")} ${ctx.players[state.turn].displayName} (${state.turn === 0 ? T("Kuning", "Yellow") : T("Merah", "Red")})`);
        ctx.setSideInfo(T(`Arahkan atau ketuk kolom untuk menjatuhkan koin. Susun <b>4 sejajar</b> (datar/tegak/diagonal) untuk menang!`, `Hover or tap any column to drop a coin. Align <b>4 in a row</b> to win!`));
      }

      function onColClick(c) {
        if (!isMyTurn()) return;
        setHover(c);
        if (ctx.mode === "p2p") { ctx.sendAction({ type: "drop", col: c }); if (ctx.isHost) drop(c); }
        else drop(c);
      }

      render(false); maybeAi();
      return {
        destroy() { destroyed = true; clearTimeout(aiTimer); },
        restart() {
          state = { board: Array.from({ length: ROWS }, () => Array(COLS).fill(-1)), turn: 0, winner: null, winCells: [], last: null };
          busy = false;
          if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
          render(false); maybeAi();
        },
        handleAction(data, fromIdx) { if (data && data.type === "drop" && ctx.isHost && fromIdx === state.turn) drop(data.col); },
        applyState(ns) {
          if (!ns || !ns.board) return;
          const prevW = state.winner;
          const changedLast = ns.last && (!state.last || ns.last[0] !== state.last[0] || ns.last[1] !== state.last[1]);
          state = ns; busy = false; render(!!changedLast);
          if (prevW === null && state.winner !== null) spawnConfetti(ctx.boardHost);
        },
      };
    },
  };
})();
