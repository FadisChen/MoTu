(function () {
  "use strict";

  var content = document.getElementById("content");
  var modal = document.getElementById("zoom-modal");
  var stage = document.getElementById("zoom-stage");
  var canvas = document.getElementById("zoom-canvas");
  var hint = document.getElementById("zoom-hint");
  var zoomTitle = document.getElementById("zoom-title");
  var zoomPct = document.getElementById("zoom-pct");
  var markdown = "";
  var diagramSources = {};
  var diagramCounter = 0;
  var diagramZoomEnabled = true;
  var rendering = false;
  var renderPending = false, pendingPreserveScroll = false;
  var mermaidLoading = null;
  var scale = 1, panX = 0, panY = 0;
  var MIN_SCALE = 1, MAX_SCALE = 4;
  var pointers = {}, pinch = null;

  var md = window.markdownit({
    html: false,
    linkify: true,
    breaks: false,
    typographer: false
  });
  var defaultFence = md.renderer.rules.fence || function (tokens, idx, options, env, self) {
    return self.renderToken(tokens, idx, options);
  };

  md.renderer.rules.table_open = function () {
    return '<div class="table-scroll"><table>';
  };
  md.renderer.rules.table_close = function () {
    return '</table></div>';
  };

  md.renderer.rules.image = function (tokens, idx) {
    var token = tokens[idx];
    var alt = escapeHtml(token.content || "圖片");
    return '<span class="image-placeholder">[圖片：' + alt + ']</span>';
  };

  md.renderer.rules.fence = function (tokens, idx, options, env, self) {
    var token = tokens[idx];
    var info = (token.info || "").trim().split(/\s+/)[0].toLowerCase();
    if (info !== "mermaid") return defaultFence(tokens, idx, options, env, self);
    var id = "motu-diagram-" + (++diagramCounter);
    diagramSources[id] = token.content || "";
    return '<section class="diagram-frame" data-diagram-id="' + id + '" tabindex="0" role="button" aria-label="放大檢視 Mermaid 圖表">' +
      '<div class="diagram-caption"><span>mermaid · 圖表</span><span class="zoom-pill">放大</span></div>' +
      '<div class="diagram-mount" data-diagram-mount="' + id + '"></div>' +
      '</section>';
  };

  function escapeHtml(value) {
    return String(value).replace(/[&<>"']/g, function (ch) {
      return { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[ch];
    });
  }

  function applyTransform() {
    canvas.style.transform = "translate(-50%, -50%) translate(" + panX + "px," + panY + "px) scale(" + scale + ")";
    zoomPct.textContent = Math.round(scale * 100) + "%";
  }

  // The canvas is laid out at left/top 50% and transformed with
  // translate(-50%, -50%) translate(pan) scale(s) around transform-origin 0 0, so its on-screen
  // origin is canvas.getBoundingClientRect().left/top and a canvas point q lands at origin + s*q.
  // Keeping the point under (anchorX, anchorY) fixed while s -> s' therefore moves the origin by
  // (anchor - origin) * (1 - s'/s), which is added to the pan.
  function zoomAt(nextScale, anchorX, anchorY) {
    nextScale = Math.min(MAX_SCALE, Math.max(MIN_SCALE, +nextScale.toFixed(2)));
    var ratio = nextScale / scale;
    var rect = canvas.getBoundingClientRect();
    panX += (anchorX - rect.left) * (1 - ratio);
    panY += (anchorY - rect.top) * (1 - ratio);
    scale = nextScale;
    applyTransform();
  }

  function zoomAtStageCenter(nextScale) {
    var rect = stage.getBoundingClientRect();
    zoomAt(nextScale, rect.left + stage.clientWidth / 2, rect.top + stage.clientHeight / 2);
  }

  function resetView() {
    scale = 1; panX = 0; panY = 0; applyTransform();
  }

  function reportZoomState(open) {
    if (window.NativeBridge && typeof window.NativeBridge.onZoomStateChanged === "function") {
      window.NativeBridge.onZoomStateChanged(open);
    }
  }

  function openZoom(frame) {
    if (!diagramZoomEnabled) return;
    var id = frame.getAttribute("data-diagram-id");
    var mount = frame.querySelector(".diagram-mount");
    if (!mount || !mount.querySelector("svg")) return;
    canvas.innerHTML = mount.innerHTML;
    zoomTitle.textContent = "mermaid · 圖表";
    resetView();
    hint.classList.remove("is-hidden");
    modal.classList.add("is-open");
    modal.setAttribute("aria-hidden", "false");
    reportZoomState(true);
  }

  function closeZoom() {
    if (!modal.classList.contains("is-open")) return false;
    modal.classList.remove("is-open");
    modal.setAttribute("aria-hidden", "true");
    canvas.innerHTML = "";
    pointers = {};
    stage.classList.remove("is-dragging");
    reportZoomState(false);
    return true;
  }

  function hideHint() { hint.classList.add("is-hidden"); }

  function wireFrames() {
    Array.prototype.forEach.call(document.querySelectorAll(".diagram-frame"), function (frame) {
      frame.classList.toggle("zoom-disabled", !diagramZoomEnabled);
      frame.querySelector(".zoom-pill").style.display = diagramZoomEnabled ? "inline-block" : "none";
      frame.onclick = function () { openZoom(frame); };
      frame.onkeydown = function (event) {
        if (diagramZoomEnabled && (event.key === "Enter" || event.key === " ")) {
          event.preventDefault(); openZoom(frame);
        }
      };
    });
  }

  function loadMermaid() {
    if (window.mermaid) return Promise.resolve(window.mermaid);
    if (!mermaidLoading) {
      mermaidLoading = new Promise(function (resolve, reject) {
        var script = document.createElement("script");
        script.src = "lib/mermaid.min.js";
        script.onload = function () {
          try {
            if (!window.mermaid) throw new Error("Mermaid renderer is unavailable");
            window.mermaid.initialize({
              startOnLoad: false,
              securityLevel: "strict",
              theme: "base",
              fontFamily: "Noto Sans TC, sans-serif",
              themeVariables: {
                primaryColor: "#ffffff",
                primaryTextColor: "#1b2321",
                primaryBorderColor: "#1b2321",
                lineColor: "#12897a",
                secondaryColor: "#f5f3ea",
                tertiaryColor: "#fbfaf6",
                fontSize: "14px"
              }
            });
            resolve(window.mermaid);
          } catch (error) {
            reject(error);
          }
        };
        script.onerror = function () {
          script.remove();
          reject(new Error("Mermaid renderer is unavailable"));
        };
        document.head.appendChild(script);
      });
      mermaidLoading.catch(function () { mermaidLoading = null; });
    }
    return mermaidLoading;
  }

  async function renderDiagrams() {
    var errorCount = 0;
    var mounts = document.querySelectorAll("[data-diagram-mount]");
    if (mounts.length) {
      var mermaid = null;
      try {
        mermaid = await loadMermaid();
      } catch (error) {
        mermaid = null;
      }
      for (var i = 0; i < mounts.length; i += 1) {
        var mount = mounts[i];
        var id = mount.getAttribute("data-diagram-mount");
        try {
          if (!mermaid) {
            errorCount += 1;
            mount.innerHTML = '<div class="diagram-error">圖表元件無法載入<code>' + escapeHtml(diagramSources[id] || "") + '</code></div>';
            continue;
          }
          var rendered = await mermaid.render(id, diagramSources[id] || "");
          mount.innerHTML = rendered.svg;
          if (rendered.bindFunctions) rendered.bindFunctions(mount);
        } catch (error) {
          errorCount += 1;
          mount.innerHTML = '<div class="diagram-error">圖表語法無法解析<code>' + escapeHtml(diagramSources[id] || "") + '</code></div>';
        }
      }
    }
    wireFrames();
    return errorCount;
  }

  async function renderPass(preserveScroll) {
    var scrollY = preserveScroll ? window.scrollY : 0;
    try {
      markdown = window.NativeBridge.getMarkdownContent();
      diagramSources = {};
      content.innerHTML = md.render(markdown || "");
      var errorCount = await renderDiagrams();
      window.scrollTo(0, scrollY);
      if (window.NativeBridge && typeof window.NativeBridge.onRenderFinished === "function") {
        window.NativeBridge.onRenderFinished(errorCount);
      }
    } catch (error) {
      content.innerHTML = '<div class="diagram-error">文件渲染失敗</div>';
      if (window.NativeBridge && typeof window.NativeBridge.onFatalRenderError === "function") {
        window.NativeBridge.onFatalRenderError(String(error && error.message || error));
      }
    }
  }

  async function renderDocument(preserveScroll) {
    if (rendering) {
      renderPending = true;
      pendingPreserveScroll = preserveScroll === true;
      return;
    }
    rendering = true;
    try {
      var preserve = preserveScroll === true;
      do {
        renderPending = false;
        await renderPass(preserve);
        preserve = pendingPreserveScroll;
      } while (renderPending);
    } finally {
      rendering = false;
    }
  }

  function applySettings(contentScalePercent, zoomEnabled) {
    var percent = Number(contentScalePercent);
    if (![85, 100, 115, 130].includes(percent)) percent = 100;
    document.documentElement.style.setProperty("--content-scale", String(percent / 100));
    diagramZoomEnabled = Boolean(zoomEnabled);
    wireFrames();
    if (!diagramZoomEnabled) closeZoom();
  }

  stage.addEventListener("pointerdown", function (event) {
    pointers[event.pointerId] = { x: event.clientX, y: event.clientY };
    stage.classList.add("is-dragging");
    stage.setPointerCapture(event.pointerId);
    hideHint();
  });
  stage.addEventListener("pointermove", function (event) {
    var pointer = pointers[event.pointerId];
    if (!pointer) return;
    // Pan only for a single pointer; with two or more it is a pinch, not a drag.
    if (Object.keys(pointers).length === 1) {
      panX += event.clientX - pointer.x;
      panY += event.clientY - pointer.y;
      applyTransform();
    }
    pointer.x = event.clientX; pointer.y = event.clientY;
  });
  function endDrag(event) {
    delete pointers[event.pointerId];
    if (!Object.keys(pointers).length) stage.classList.remove("is-dragging");
  }
  stage.addEventListener("pointerup", endDrag);
  stage.addEventListener("pointercancel", endDrag);
  stage.addEventListener("pointerleave", endDrag);
  stage.addEventListener("wheel", function (event) {
    event.preventDefault();
    zoomAt(scale + (event.deltaY > 0 ? -.15 : .15), event.clientX, event.clientY);
    hideHint();
  }, { passive: false });
  stage.addEventListener("touchstart", function (event) {
    if (event.touches.length === 2) {
      pinch = { dist: touchDistance(event.touches), scale: scale };
      hideHint();
    }
  }, { passive: true });
  stage.addEventListener("touchmove", function (event) {
    if (event.touches.length === 2 && pinch) {
      event.preventDefault();
      zoomAt(
        pinch.scale * touchDistance(event.touches) / pinch.dist,
        (event.touches[0].clientX + event.touches[1].clientX) / 2,
        (event.touches[0].clientY + event.touches[1].clientY) / 2
      );
    }
  }, { passive: false });
  stage.addEventListener("touchend", function (event) {
    if (event.touches.length < 2) pinch = null;
  });
  function touchDistance(touches) {
    var dx = touches[0].clientX - touches[1].clientX;
    var dy = touches[0].clientY - touches[1].clientY;
    return Math.sqrt(dx * dx + dy * dy);
  }

  document.getElementById("zoom-close").addEventListener("click", closeZoom);
  document.getElementById("zoom-in").addEventListener("click", function () {
    zoomAtStageCenter(scale + .4); hideHint();
  });
  document.getElementById("zoom-out").addEventListener("click", function () {
    zoomAtStageCenter(scale - .4); hideHint();
  });
  document.getElementById("zoom-reset").addEventListener("click", resetView);
  document.addEventListener("keydown", function (event) {
    if (event.key === "Escape") closeZoom();
  });

  window.MoTu = {
    renderDocument: renderDocument,
    applySettings: applySettings,
    closeZoom: closeZoom
  };
  applySettings(100, true);
}());
