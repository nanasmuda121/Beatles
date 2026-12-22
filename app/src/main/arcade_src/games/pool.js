(function () {
  window.ArcadeGames = window.ArcadeGames || {};

  const W = 760, H = 416;
  const PAD = 34;
  const R = 11.5;
  const POCKET_R = 21.5;
  const FRICTION = 0.986;
  const POCKETS = [
    [PAD, PAD], [W / 2, PAD - 3], [W - PAD, PAD],
    [PAD, H - PAD], [W / 2, H - PAD + 3], [W - PAD, H - PAD],
  ];
  const BALL_COLORS = {
    0: "#ffffff",
    1: "#f59e0b", 2: "#2563eb", 3: "#dc2626", 4: "#7c3aed",
    5: "#ea580c", 6: "#16a34a", 7: "#991b1b", 8: "#111827",
    9: "#f59e0b", 10: "#2563eb", 11: "#dc2626", 12: "#7c3aed",
    13: "#ea580c", 14: "#16a34a", 15: "#991b1b",
  };

  function rackBalls() {
    const balls = [{ id: 0, x: PAD + 170, y: H / 2, vx: 0, vy: 0, potted: false }];
    const order = [1, 9, 2, 10, 8, 3, 11, 4, 12, 5, 13, 6, 14, 7, 15];
    const startX = W - PAD - 205, dx = R * 1.78;
    let idx = 0;
    for (let col = 0; col < 5; col++) {
      for (let row = 0; row < col + 1; row++) {
        balls.push({ id: order[idx++], x: startX + col * dx, y: H / 2 + (row - col / 2) * (R * 2.08), vx: 0, vy: 0, potted: false });
      }
    }
    return balls;
  }
  const groupOf = (id) => (id >= 1 && id <= 7 ? "solid" : id >= 9 && id <= 15 ? "stripe" : id === 8 ? "8" : "cue");

  const T = (id, en) => (window.ArcadeI18n ? ArcadeI18n.t(id, en) : id);

  window.ArcadeGames.pool = {
    id: "pool",
    name: "8-Ball Pool",
    getName: () => "8-Ball Pool",
    icon: "🎱",
    color: "#10b981",
    minPlayers: 2,
    maxPlayers: 2,
    supportsSolo: true,
    desc: "Kontrol dari gagang stik (membelakangi bola): tarik stik ke belakang di meja atau slider samping untuk menembak!",
    getDesc: () => T(
      "Kontrol dari gagang stik (membelakangi bola): tarik stik ke belakang di meja atau slider samping untuk menembak!",
      "Stick-handle aiming (opposite the cue ball): rotate the cue behind the white ball and pull the stick bar to shoot!"
    ),
    mount(ctx) {
      let state = {
        balls: rackBalls(), turn: 0, groups: [null, null], ballInHand: false, winner: null,
        note: "Pegang & geser di belakang bola putih untuk mengarahkan stik, lalu tarik batang stik!",
      };
      let moving = false, aimAngle = 0, pullPower = 0, presetPower = 65;
      let draggingStickAim = false, draggingCuePlace = false, pullingBar = false;
      let turnPotted = [], rafId = null, destroyed = false, aiTimer = null;

      ctx.boardHost.innerHTML = "";
      const wrap = document.createElement("div"); wrap.className = "pool-wrap";
      const arena = document.createElement("div"); arena.className = "pool-arena";
      const canvas = document.createElement("canvas");
      canvas.width = W; canvas.height = H; canvas.className = "pool-canvas";
      const c2d = canvas.getContext("2d");

      // Miniclip-style pull-back stick bar (vertical on desktop, full-width horizontal on mobile)
      const stickBar = document.createElement("div"); stickBar.className = "pool-stick-bar"; stickBar.title = "Tarik untuk mengisi tenaga lalu lepas!";
      const stickFill = document.createElement("div"); stickFill.className = "pool-stick-fill";
      const stickKnob = document.createElement("div"); stickKnob.className = "pool-stick-knob";
      const stickLbl = document.createElement("div"); stickLbl.className = "pool-stick-label";
      stickBar.append(stickFill, stickKnob, stickLbl);
      arena.append(canvas, stickBar);

      const controls = document.createElement("div"); controls.className = "pool-controls";
      const pLbl = document.createElement("span"); pLbl.style.fontWeight = "800"; pLbl.textContent = T("Tenaga: 0%", "Power: 0%");
      const hint = document.createElement("span"); hint.style.color = "var(--muted)"; hint.textContent = T("Putar gagang stik di belakang bola putih", "Drag cue stick handle behind the white ball");
      const fsBtn = document.createElement("button"); fsBtn.className = "btn sm cyan"; fsBtn.textContent = T("⛶ Perbesar", "⛶ Fullscreen");
      const shootBtn = document.createElement("button"); shootBtn.className = "btn sm green"; shootBtn.textContent = T("🎱 Tembak (65%)", "🎱 Shoot (65%)");
      controls.append(pLbl, hint, fsBtn, shootBtn);
      wrap.append(arena, controls);
      ctx.boardHost.appendChild(wrap);

      const isHorizBar = () => window.innerWidth <= 720 && !wrap.classList.contains("fullscreen");
      const syncStickLbl = () => { if (!pullingBar) stickLbl.textContent = isHorizBar() ? T("TARIK STIK →", "PULL STICK →") : T("STIK", "CUE"); };
      syncStickLbl();
      window.addEventListener("resize", syncStickLbl);
      fsBtn.onclick = () => {
        const on = wrap.classList.toggle("fullscreen");
        fsBtn.textContent = on ? T("✕ Tutup Penuh", "✕ Exit Full") : T("⛶ Perbesar", "⛶ Fullscreen");
        syncStickLbl();
        if (on && screen.orientation && screen.orientation.lock) {
          screen.orientation.lock("landscape").catch(() => {});
        } else if (!on && screen.orientation && screen.orientation.unlock) {
          try { screen.orientation.unlock(); } catch {}
        }
      };

      const cueBall = () => state.balls.find((b) => b.id === 0);
      function isMyTurn() {
        if (state.winner !== null || moving) return false;
        if (ctx.mode === "p2p") return ctx.myIndex === state.turn;
        if (ctx.mode === "solo") return !ctx.players[state.turn].isBot;
        return true;
      }
      function canvasPoint(e) {
        const rect = canvas.getBoundingClientRect();
        const pt = e.touches ? e.touches[0] : e;
        return { x: ((pt.clientX - rect.left) / rect.width) * W, y: ((pt.clientY - rect.top) / rect.height) * H };
      }
      function placeCue(x, y) {
        const cb = cueBall(); if (!cb) return;
        cb.potted = false; cb.vx = 0; cb.vy = 0;
        cb.x = Math.max(PAD + R + 2, Math.min(W - PAD - R - 2, x));
        cb.y = Math.max(PAD + R + 2, Math.min(H - PAD - R - 2, y));
      }

      // STICK-BASED AIM: pointer holds the stick handle BEHIND the cue ball,
      // so the shot direction points AWAY from the stick/finger through the cue ball!
      function updateAimFromStickPoint(pt) {
        const cb = cueBall(); if (!cb || cb.potted) return;
        const dx = cb.x - pt.x; // Opposite of stick position relative to cue ball
        const dy = cb.y - pt.y;
        if (Math.hypot(dx, dy) > 4) {
          aimAngle = Math.atan2(dy, dx);
        }
      }

      function onCanvasDown(e) {
        if (!isMyTurn()) return;
        e.preventDefault();
        const pt = canvasPoint(e);
        const cb = cueBall();
        if (state.ballInHand && cb && Math.hypot(pt.x - cb.x, pt.y - cb.y) < R * 2.8) {
          draggingCuePlace = true;
          placeCue(pt.x, pt.y);
          return;
        }
        draggingStickAim = true;
        updateAimFromStickPoint(pt);
      }
      function onWinMove(e) {
        if (pullingBar) {
          e.preventDefault();
          const rect = stickBar.getBoundingClientRect();
          const horiz = isHorizBar();
          const pt = e.touches ? e.touches[0] : e;
          const pct = Math.max(0, Math.min(1, horiz ? (pt.clientX - rect.left) / rect.width : (pt.clientY - rect.top) / rect.height));
          pullPower = Math.round(pct * 100);
          if (horiz) {
            stickFill.style.width = `${pullPower}%`; stickFill.style.height = "100%";
            stickKnob.style.left = `${6 + pct * 30}%`; stickKnob.style.top = "50%";
          } else {
            stickFill.style.height = `${pullPower}%`; stickFill.style.width = "100%";
            stickKnob.style.top = `${8 + pct * 22}%`; stickKnob.style.left = "50%";
          }
          stickLbl.textContent = `${pullPower}%`;
          pLbl.textContent = `Tenaga: ${pullPower}%`;
          return;
        }
        if (!draggingStickAim && !draggingCuePlace) return;
        e.preventDefault();
        const pt = canvasPoint(e);
        if (draggingCuePlace) placeCue(pt.x, pt.y);
        else updateAimFromStickPoint(pt);
      }
      function onWinUp() {
        if (pullingBar) {
          pullingBar = false;
          const pwr = pullPower;
          pullPower = 0;
          if (isHorizBar()) {
            stickFill.style.width = "0%"; stickKnob.style.left = "6%"; stickLbl.textContent = "TARIK STIK →";
          } else {
            stickFill.style.height = "0%"; stickKnob.style.top = "8%"; stickLbl.textContent = "STIK";
          }
          pLbl.textContent = "Tenaga: 0%";
          if (pwr >= 10 && isMyTurn()) {
            presetPower = pwr;
            shootBtn.textContent = `🎱 Tembak (${presetPower}%)`;
            executePlayerShot(pwr);
          }
        }
        draggingStickAim = false;
        draggingCuePlace = false;
      }

      stickBar.addEventListener("pointerdown", (e) => {
        if (!isMyTurn()) return;
        e.preventDefault();
        pullingBar = true;
      });
      canvas.addEventListener("pointerdown", onCanvasDown);
      window.addEventListener("pointermove", onWinMove);
      window.addEventListener("pointerup", onWinUp);
      window.addEventListener("pointercancel", onWinUp);

      function executePlayerShot(pwr) {
        const speed = 4.5 + (pwr / 100) * 17.0;
        const vx = Math.cos(aimAngle) * speed;
        const vy = Math.sin(aimAngle) * speed;
        if (ctx.mode === "p2p") {
          const cb = cueBall();
          ctx.sendAction({ type: "shoot", vx, vy, cueX: cb.x, cueY: cb.y });
          if (ctx.isHost) fireShot(vx, vy, false);
        } else fireShot(vx, vy, false);
      }
      shootBtn.onclick = () => { if (isMyTurn()) executePlayerShot(presetPower); };

      function fireShot(vx, vy, fromRemote = false) {
        const cb = cueBall(); if (!cb) return;
        cb.potted = false; cb.vx = vx; cb.vy = vy;
        state.ballInHand = false; turnPotted = []; moving = true;
        ArcadeAudio.ballHit(Math.hypot(vx, vy) / 20);
        if (ctx.mode === "p2p" && ctx.isHost && !fromRemote) {
          ctx.broadcastAction({ type: "shot", vx, vy, cueX: cb.x, cueY: cb.y }, state.turn);
        }
        updateHud();
      }

      function physicsStep() {
        if (!moving) return;
        const sub = 3;
        for (let s = 0; s < sub; s++) {
          for (const b of state.balls) {
            if (b.potted) continue;
            b.x += b.vx / sub; b.y += b.vy / sub;
            let inP = false;
            for (const [px, py] of POCKETS) {
              if (Math.hypot(b.x - px, b.y - py) < POCKET_R) {
                b.potted = true; b.vx = 0; b.vy = 0; turnPotted.push(b.id); ArcadeAudio.pocket(); inP = true; break;
              }
            }
            if (inP) continue;
            if (b.x < PAD + R) { b.x = PAD + R; b.vx = Math.abs(b.vx) * 0.88; }
            if (b.x > W - PAD - R) { b.x = W - PAD - R; b.vx = -Math.abs(b.vx) * 0.88; }
            if (b.y < PAD + R) { b.y = PAD + R; b.vy = Math.abs(b.vy) * 0.88; }
            if (b.y > H - PAD - R) { b.y = H - PAD - R; b.vy = -Math.abs(b.vy) * 0.88; }
          }
          for (let i = 0; i < state.balls.length; i++) {
            const a = state.balls[i]; if (a.potted) continue;
            for (let j = i + 1; j < state.balls.length; j++) {
              const b = state.balls[j]; if (b.potted) continue;
              const dx = b.x - a.x, dy = b.y - a.y, dist = Math.hypot(dx, dy);
              if (dist > 0 && dist < R * 2) {
                const nx = dx / dist, ny = dy / dist, ov = (R * 2 - dist) / 2;
                a.x -= nx * ov; a.y -= ny * ov; b.x += nx * ov; b.y += ny * ov;
                const rel = (b.vx - a.vx) * nx + (b.vy - a.vy) * ny;
                if (rel < 0) {
                  const imp = -rel * 0.96;
                  a.vx -= imp * nx; a.vy -= imp * ny; b.vx += imp * nx; b.vy += imp * ny;
                  if (Math.abs(rel) > 1.2) ArcadeAudio.ballHit(Math.abs(rel) / 14);
                }
              }
            }
          }
        }
        let any = false;
        for (const b of state.balls) {
          if (b.potted) continue;
          b.vx *= FRICTION; b.vy *= FRICTION;
          if (Math.hypot(b.vx, b.vy) < 0.08) { b.vx = 0; b.vy = 0; } else any = true;
        }
        if (!any) { moving = false; resolveTurn(); }
      }

      const remainingFor = (pIdx) => {
        const g = state.groups[pIdx];
        return !g ? 7 : state.balls.filter((b) => !b.potted && groupOf(b.id) === g).length;
      };

      function resolveTurn() {
        const pIdx = state.turn, opp = 1 - pIdx;
        const scratched = turnPotted.includes(0), potted8 = turnPotted.includes(8);
        const colored = turnPotted.filter((id) => id !== 0 && id !== 8);
        if (potted8) {
          if (!scratched && state.groups[pIdx] && remainingFor(pIdx) === 0) {
            state.winner = pIdx; state.note = `🏆 ${ctx.players[pIdx].displayName} memasukkan #8 & MENANG!`; ArcadeAudio.win();
          } else {
            state.winner = opp; state.note = `💀 #8 terlalu cepat/scratch! ${ctx.players[opp].displayName} MENANG!`; ArcadeAudio.lose();
          }
        } else {
          let keep = false;
          if (!state.groups[pIdx] && colored.length > 0) {
            const g = groupOf(colored[0]);
            state.groups[pIdx] = g; state.groups[opp] = g === "solid" ? "stripe" : "solid";
            keep = !scratched;
            state.note = `${ctx.players[pIdx].displayName} dapat ${g === "solid" ? "SOLID (1–7)" : "STRIPE (9–15)"}!`;
          } else if (colored.some((id) => groupOf(id) === state.groups[pIdx]) && !scratched) {
            keep = true; state.note = `Bagus! ${ctx.players[pIdx].displayName} lanjut menembak.`;
          } else {
            state.note = scratched ? "Foul! Bola putih masuk — Ball-in-Hand!" : `Giliran ${ctx.players[opp].displayName}.`;
          }
          if (scratched) {
            const cb = cueBall(); cb.potted = false; cb.x = PAD + 170; cb.y = H / 2; cb.vx = 0; cb.vy = 0; state.ballInHand = true;
          }
          if (!keep || scratched) state.turn = opp;
        }
        updateHud();
        if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
        maybeAi();
      }

      function maybeAi() {
        clearTimeout(aiTimer);
        if (destroyed || state.winner !== null || moving || ctx.mode === "p2p") return;
        if (!ctx.players[state.turn].isBot) return;
        aiTimer = setTimeout(() => {
          if (destroyed || state.winner !== null || moving) return;
          const cb = cueBall(), myG = state.groups[state.turn];
          let targets = state.balls.filter((b) => !b.potted && b.id !== 0 && (!myG ? b.id !== 8 : remainingFor(state.turn) === 0 ? b.id === 8 : groupOf(b.id) === myG));
          if (!targets.length) targets = state.balls.filter((b) => !b.potted && b.id !== 0);
          let best = { sc: -1e9, ang: 0, spd: 13 };
          for (const tb of targets) for (const [px, py] of POCKETS) {
            const tx = px - tb.x, ty = py - tb.y, td = Math.hypot(tx, ty) || 1;
            const gx = tb.x - (tx / td) * (R * 2), gy = tb.y - (ty / td) * (R * 2);
            const sx = gx - cb.x, sy = gy - cb.y, sd = Math.hypot(sx, sy) || 1;
            const align = (sx * tx + sy * ty) / (sd * td);
            if (align > 0.25) {
              const sc = align * 100 - sd * 0.08 - td * 0.05;
              if (sc > best.sc) best = { sc, ang: Math.atan2(sy, sx), spd: Math.min(18, 9 + sd * 0.025) };
            }
          }
          const jit = ctx.difficulty === "easy" ? 0.12 : ctx.difficulty === "hard" ? 0.02 : 0.06;
          aimAngle = best.ang + (Math.random() - 0.5) * jit;
          fireShot(Math.cos(aimAngle) * best.spd, Math.sin(aimAngle) * best.spd, false);
        }, 760);
      }

      function updateHud() {
        const s0 = state.groups[0] ? 7 - remainingFor(0) : state.balls.filter((b) => b.potted && b.id !== 0).length;
        const s1 = state.groups[1] ? 7 - remainingFor(1) : 0;
        ctx.updateScores([s0, s1], state.winner !== null ? -1 : state.turn);
        const gl = (i) => state.groups[i] === "solid" ? "Solid 1–7" : state.groups[i] === "stripe" ? "Stripe 9–15" : T("Terbuka", "Open");
        ctx.setStatus(state.winner !== null ? state.note : `${T("Giliran", "Turn:")} ${ctx.players[state.turn].displayName} (${gl(state.turn)}) • ${state.note}`);
        ctx.setSideInfo(`
          <div>${ctx.escapeHtml(ctx.players[0].displayName)}: <b>${gl(0)}</b></div>
          <div style="margin-bottom:8px;">${ctx.escapeHtml(ctx.players[1].displayName)}: <b>${gl(1)}</b></div>
          <div style="color:var(--muted);">${T("<b>Cara Main:</b> Pegang sisi <b>belakang bola putih</b> (gagang stik) lalu putar untuk membidik. Tarik <b>batang stik</b> lalu lepas untuk menembak!", "<b>How to Play:</b> Hold behind the <b>white cue ball</b> to aim. Pull the <b>cue bar</b> and release to shoot!")}${state.ballInHand ? T("<br><b style='color:#fde047;'>Ball-in-Hand:</b> Seret bola putih!", "<br><b style='color:#fde047;'>Ball-in-Hand:</b> Drag the cue ball!") : ""}</div>
        `);
        shootBtn.disabled = !isMyTurn();
      }

      function draw() {
        if (destroyed) return;
        physicsStep();

        // Mahogany wood frame with diamond sights
        const wg = c2d.createLinearGradient(0, 0, 0, H);
        wg.addColorStop(0, "#6e391b"); wg.addColorStop(0.5, "#4a240e"); wg.addColorStop(1, "#3b1b09");
        c2d.fillStyle = wg; c2d.fillRect(0, 0, W, H);
        c2d.strokeStyle = "#a16236"; c2d.lineWidth = 4; c2d.strokeRect(4, 4, W - 8, H - 8);
        c2d.fillStyle = "#e2c799";
        for (let i = 1; i <= 7; i++) if (i !== 4) {
          const x = PAD + ((W - PAD * 2) * i) / 8;
          c2d.fillRect(x - 2.5, 13, 5, 5);
          c2d.fillRect(x - 2.5, H - 18, 5, 5);
        }

        // Emerald cloth with overhead lamp vignette
        const cg = c2d.createRadialGradient(W / 2, H / 2, 30, W / 2, H / 2, W * 0.58);
        cg.addColorStop(0, "#1d9a61"); cg.addColorStop(1, "#09472b");
        c2d.fillStyle = cg; c2d.fillRect(PAD, PAD, W - PAD * 2, H - PAD * 2);
        c2d.strokeStyle = "rgba(0,0,0,0.32)"; c2d.lineWidth = 6; c2d.strokeRect(PAD, PAD, W - PAD * 2, H - PAD * 2);
        c2d.strokeStyle = "rgba(255,255,255,0.22)"; c2d.lineWidth = 1.5;
        c2d.beginPath(); c2d.moveTo(PAD + 170, PAD); c2d.lineTo(PAD + 170, H - PAD); c2d.stroke();

        // Pockets
        for (const [px, py] of POCKETS) {
          c2d.fillStyle = "#05070b"; c2d.beginPath(); c2d.arc(px, py, POCKET_R, 0, Math.PI * 2); c2d.fill();
          c2d.strokeStyle = "#d4a359"; c2d.lineWidth = 2.6; c2d.stroke();
        }

        // Aim guide + ghost ball + target deflection + real cue stick
        const cb = cueBall();
        if (cb && !cb.potted && !moving && state.winner === null && isMyTurn()) {
          const dx = Math.cos(aimAngle), dy = Math.sin(aimAngle);
          let gx = cb.x, gy = cb.y, hitBall = null;
          for (let dist = R * 2; dist < 640; dist += 2.5) {
            const tx = cb.x + dx * dist, ty = cb.y + dy * dist;
            if (tx < PAD + R || tx > W - PAD - R || ty < PAD + R || ty > H - PAD - R) { gx = tx; gy = ty; break; }
            const hit = state.balls.find((b) => !b.potted && b.id !== 0 && Math.hypot(b.x - tx, b.y - ty) <= R * 2);
            if (hit) { gx = tx; gy = ty; hitBall = hit; break; }
            gx = tx; gy = ty;
          }
          c2d.save();
          c2d.setLineDash([7, 6]); c2d.strokeStyle = "rgba(255,255,255,0.82)"; c2d.lineWidth = 2;
          c2d.beginPath(); c2d.moveTo(cb.x, cb.y); c2d.lineTo(gx, gy); c2d.stroke();
          c2d.setLineDash([]);
          c2d.strokeStyle = "#ffffff"; c2d.lineWidth = 1.6;
          c2d.beginPath(); c2d.arc(gx, gy, R, 0, Math.PI * 2); c2d.stroke();

          if (hitBall) {
            const nx = hitBall.x - gx, ny = hitBall.y - gy, nd = Math.hypot(nx, ny) || 1;
            c2d.strokeStyle = "#fde047"; c2d.lineWidth = 2.4;
            c2d.beginPath(); c2d.moveTo(hitBall.x, hitBall.y);
            c2d.lineTo(hitBall.x + (nx / nd) * 85, hitBall.y + (ny / nd) * 85); c2d.stroke();
          }

          // Realistic Cue Stick behind the cue ball (pulled back live when dragging slider!)
          const pullPx = 20 + ((pullPower || presetPower * 0.2) / 100) * 62;
          const x1 = cb.x - dx * pullPx, y1 = cb.y - dy * pullPx;
          const x2 = cb.x - dx * (pullPx + 185), y2 = cb.y - dy * (pullPx + 185);
          c2d.lineCap = "round";
          // Shadow
          c2d.strokeStyle = "rgba(0,0,0,0.34)"; c2d.lineWidth = 9;
          c2d.beginPath(); c2d.moveTo(x1 + 3, y1 + 4); c2d.lineTo(x2 + 3, y2 + 4); c2d.stroke();
          // Shaft maple -> wrap -> butt
          c2d.strokeStyle = "#e8c48d"; c2d.lineWidth = 6.5;
          c2d.beginPath(); c2d.moveTo(x1, y1); c2d.lineTo(x2, y2); c2d.stroke();
          c2d.strokeStyle = "#1f2937"; c2d.lineWidth = 7.5;
          c2d.beginPath(); c2d.moveTo(cb.x - dx * (pullPx + 95), cb.y - dy * (pullPx + 95)); c2d.lineTo(cb.x - dx * (pullPx + 150), cb.y - dy * (pullPx + 150)); c2d.stroke();
          c2d.strokeStyle = "#f8fafc"; c2d.lineWidth = 6.5;
          c2d.beginPath(); c2d.moveTo(x1, y1); c2d.lineTo(cb.x - dx * (pullPx + 9), cb.y - dy * (pullPx + 9)); c2d.stroke();
          c2d.strokeStyle = "#38bdf8"; c2d.lineWidth = 6.5;
          c2d.beginPath(); c2d.moveTo(x1, y1); c2d.lineTo(cb.x - dx * (pullPx + 3), cb.y - dy * (pullPx + 3)); c2d.stroke();
          c2d.restore();
        }

        // Balls
        for (const b of state.balls) {
          if (b.potted) continue;
          c2d.fillStyle = "rgba(0,0,0,0.36)"; c2d.beginPath(); c2d.arc(b.x + 2.5, b.y + 3.5, R, 0, Math.PI * 2); c2d.fill();
          const col = BALL_COLORS[b.id], isStripe = b.id >= 9 && b.id <= 15;
          c2d.fillStyle = isStripe ? "#f8fafc" : col;
          c2d.beginPath(); c2d.arc(b.x, b.y, R, 0, Math.PI * 2); c2d.fill();
          if (isStripe) {
            c2d.save(); c2d.beginPath(); c2d.arc(b.x, b.y, R, 0, Math.PI * 2); c2d.clip();
            c2d.fillStyle = col; c2d.fillRect(b.x - R, b.y - R * 0.52, R * 2, R * 1.04); c2d.restore();
          }
          if (b.id > 0) {
            c2d.fillStyle = "#fff"; c2d.beginPath(); c2d.arc(b.x, b.y, R * 0.48, 0, Math.PI * 2); c2d.fill();
            c2d.fillStyle = "#0f172a"; c2d.font = "bold 9px Inter, sans-serif";
            c2d.textAlign = "center"; c2d.textBaseline = "middle"; c2d.fillText(String(b.id), b.x, b.y + 0.5);
          }
          c2d.fillStyle = "rgba(255,255,255,0.42)"; c2d.beginPath(); c2d.arc(b.x - R * 0.34, b.y - R * 0.34, R * 0.25, 0, Math.PI * 2); c2d.fill();
        }
        rafId = requestAnimationFrame(draw);
      }

      updateHud(); draw(); maybeAi();

      return {
        destroy() {
          destroyed = true; clearTimeout(aiTimer); cancelAnimationFrame(rafId);
          window.removeEventListener("pointermove", onWinMove);
          window.removeEventListener("pointerup", onWinUp);
          window.removeEventListener("pointercancel", onWinUp);
          window.removeEventListener("resize", syncStickLbl);
        },
        restart() {
          state = { balls: rackBalls(), turn: 0, groups: [null, null], ballInHand: false, winner: null, note: "Break ulang! Pegang gagang stik lalu tarik batang kanan!" };
          moving = false; pullPower = 0;
          if (ctx.mode === "p2p" && ctx.isHost) ctx.broadcastState(state);
          updateHud(); maybeAi();
        },
        handleAction(data, fromIdx) {
          if (!data) return;
          if (data.type === "shot" && !ctx.isHost && !moving) {
            const cb = cueBall(); if (cb && typeof data.cueX === "number") { cb.x = data.cueX; cb.y = data.cueY; }
            fireShot(data.vx, data.vy, true); return;
          }
          if (data.type !== "shoot" || !ctx.isHost || fromIdx !== state.turn || moving) return;
          const cb = cueBall(); if (cb && typeof data.cueX === "number") { cb.x = data.cueX; cb.y = data.cueY; }
          fireShot(data.vx, data.vy, false);
        },
        applyState(ns) { if (!ns || !ns.balls) return; state = ns; moving = false; updateHud(); },
      };
    },
  };
})();
