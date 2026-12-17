const STORAGE_BASE = `http://${location.hostname}:8090`;
const HEALTH_POLL_INTERVAL_MS = 1000;
const HEALTH_POLL_TIMEOUT_MS = 120000;

const els = {
  sidebar: document.getElementById("sidebar"),
  sidebarToggleBtn: document.getElementById("sidebar-toggle-btn"),
  modelPicker: document.getElementById("model-picker"),
  activeModelMeta: document.getElementById("active-model-meta"),
  conversationList: document.getElementById("conversation-list"),
  conversationTitle: document.getElementById("conversation-title"),
  newConversationBtn: document.getElementById("new-conversation-btn"),
  chatMessages: document.getElementById("chat-messages"),
  chatInput: document.getElementById("chat-input"),
  sendBtn: document.getElementById("send-btn"),
  summarizeBtn: document.getElementById("summarize-btn"),
  exportBtn: document.getElementById("export-btn"),
  statusBanner: document.getElementById("status-banner"),
  errorBanner: document.getElementById("error-banner"),
};

let currentModel = "";
let currentCtxSize = null;
let conversations = [];
let activeConversation = null;
let isBusy = false;

function normalizeModelName(raw) {
  if (!raw) return "";
  const base = raw.split("/").pop().split("\\").pop();
  return base.replace(/\.gguf$/i, "");
}

function showStatus(msg) {
  if (!msg) {
    els.statusBanner.textContent = "";
    els.statusBanner.classList.add("hidden");
  } else {
    els.statusBanner.textContent = msg;
    els.statusBanner.classList.remove("hidden");
  }
}

function showError(msg, highlightSummarize = false) {
  if (!msg) {
    els.errorBanner.textContent = "";
    els.errorBanner.classList.add("hidden");
    els.summarizeBtn.classList.remove("highlight");
  } else {
    els.errorBanner.textContent = msg;
    els.errorBanner.classList.remove("hidden");
    els.summarizeBtn.classList.toggle("highlight", highlightSummarize);
  }
}

function setBusy(busy) {
  isBusy = busy;
  els.modelPicker.disabled = busy;
  els.sendBtn.disabled = busy;
  els.newConversationBtn.disabled = busy;
  els.summarizeBtn.disabled = busy;
  els.exportBtn.disabled = busy;
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function fetchLoadedModel() {
  const resp = await fetch("/v1/models");
  if (!resp.ok) {
    throw new Error(`Failed to fetch /v1/models (HTTP ${resp.status})`);
  }
  const data = await resp.json();
  const entry = (data.data && data.data[0]) || (data.models && data.models[0]) || null;
  const rawId = entry ? entry.id || entry.model || entry.name || "" : "";
  const nCtx = entry && entry.meta && entry.meta.n_ctx ? entry.meta.n_ctx : null;
  return {
    name: normalizeModelName(rawId),
    nCtx,
  };
}

async function loadModels() {
  try {
    const [loaded, availResp] = await Promise.all([
      fetchLoadedModel().catch(() => ({ name: "", nCtx: null })),
      fetch(`${STORAGE_BASE}/models/available`),
    ]);

    currentModel = loaded.name;
    currentCtxSize = loaded.nCtx;

    let available = [];
    if (availResp.ok) {
      available = await availResp.json();
    }
    if (currentModel && !available.includes(currentModel)) {
      available.unshift(currentModel);
    }

    els.modelPicker.innerHTML = "";
    if (available.length === 0) {
      const opt = document.createElement("option");
      opt.value = "";
      opt.textContent = "No models installed";
      els.modelPicker.appendChild(opt);
    } else {
      for (const name of available) {
        const opt = document.createElement("option");
        opt.value = name;
        opt.textContent = name;
        if (name === currentModel) {
          opt.selected = true;
        }
        els.modelPicker.appendChild(opt);
      }
      if (!currentModel && available.length > 0) {
        currentModel = available[0];
      }
    }

    updateModelMeta();
  } catch (err) {
    showError(`Could not load models: ${err.message}`);
  }
}

function updateModelMeta() {
  if (!currentModel) {
    els.activeModelMeta.textContent = "No active model detected";
    return;
  }
  const ctxLabel = currentCtxSize ? ` • ctx ${currentCtxSize}` : "";
  els.activeModelMeta.textContent = `Active: ${currentModel}${ctxLabel}`;
}

async function waitForServerHealthy(targetModel, isSameModel) {
  const deadline = Date.now() + HEALTH_POLL_TIMEOUT_MS;
  // Give LlamaServerService a moment to tear down the previous process before polling
  await sleep(isSameModel ? 1500 : 750);

  while (Date.now() < deadline) {
    try {
      const healthResp = await fetch("/health", { cache: "no-store" });
      if (healthResp.ok) {
        const loaded = await fetchLoadedModel();
        if (!targetModel || loaded.name === targetModel) {
          currentModel = loaded.name || targetModel;
          currentCtxSize = loaded.nCtx;
          updateModelMeta();
          return;
        }
      }
    } catch (_err) {
      // Expected while llama-server is restarting
    }
    await sleep(HEALTH_POLL_INTERVAL_MS);
  }
  throw new Error(`Timed out waiting for ${targetModel} to come back online.`);
}

async function handleModelSwitch(newModel) {
  if (!newModel || isBusy) return;
  const previousModel = currentModel;
  const isSameModel = newModel === previousModel;

  showError("");
  setBusy(true);
  showStatus(`Switching to ${newModel}... restarting llama-server (this may take a few seconds).`);

  try {
    const resp = await fetch(`${STORAGE_BASE}/models/switch`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ model: newModel }),
    });
    if (!resp.ok) {
      const errBody = await resp.text();
      throw new Error(errBody || `HTTP ${resp.status}`);
    }

    await waitForServerHealthy(newModel, isSameModel);
    showStatus("");
  } catch (err) {
    showStatus("");
    showError(`Model switch failed: ${err.message}`);
    els.modelPicker.value = previousModel;
  } finally {
    setBusy(false);
  }
}

async function loadConversations() {
  try {
    const resp = await fetch(`${STORAGE_BASE}/conversations`);
    if (!resp.ok) {
      throw new Error(`HTTP ${resp.status}`);
    }
    conversations = await resp.json();
    renderConversationList();
  } catch (err) {
    showError(`Could not reach storage server (${STORAGE_BASE}): ${err.message}`);
  }
}

function renderConversationList() {
  els.conversationList.innerHTML = "";
  for (const conv of conversations) {
    const li = document.createElement("li");
    li.className = "conversation-item" + (activeConversation && activeConversation.id === conv.id ? " active" : "");

    const titleSpan = document.createElement("span");
    titleSpan.className = "conversation-item-title";
    titleSpan.textContent = conv.title || "Untitled";
    li.appendChild(titleSpan);

    const delBtn = document.createElement("button");
    delBtn.type = "button";
    delBtn.className = "delete-conv-btn";
    delBtn.title = "Delete conversation";
    delBtn.textContent = "×";
    delBtn.addEventListener("click", async (e) => {
      e.stopPropagation();
      await deleteConversation(conv.id);
    });
    li.appendChild(delBtn);

    li.addEventListener("click", async () => {
      await selectConversation(conv.id);
      els.sidebar.classList.remove("open");
    });

    els.conversationList.appendChild(li);
  }
}

async function selectConversation(id) {
  showError("");
  try {
    const resp = await fetch(`${STORAGE_BASE}/conversations/${encodeURIComponent(id)}`);
    if (!resp.ok) {
      throw new Error(`HTTP ${resp.status}`);
    }
    activeConversation = await resp.json();
    els.conversationTitle.textContent = activeConversation.title || "New Chat";
    renderMessages();
    renderConversationList();
  } catch (err) {
    showError(`Could not load conversation: ${err.message}`);
  }
}

async function createConversation(title) {
  const convTitle = (title || "New Chat").trim() || "New Chat";
  const resp = await fetch(`${STORAGE_BASE}/conversations`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({
      title: convTitle,
      activeModel: currentModel,
    }),
  });
  if (!resp.ok) {
    throw new Error(`Failed to create conversation (HTTP ${resp.status})`);
  }
  const created = await resp.json();
  conversations = [created, ...conversations.filter((c) => c.id !== created.id)];
  activeConversation = created;
  els.conversationTitle.textContent = created.title;
  renderConversationList();
  renderMessages();
  return created;
}

async function appendMessageToStorage(conversationId, message) {
  const resp = await fetch(`${STORAGE_BASE}/conversations/${encodeURIComponent(conversationId)}/messages`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(message),
  });
  if (!resp.ok) {
    throw new Error(`Failed to save message (HTTP ${resp.status})`);
  }
  const updated = await resp.json();
  activeConversation = updated;
  conversations = conversations.map((c) => (c.id === updated.id ? updated : c));
  renderMessages();
  return updated;
}

async function deleteConversation(id) {
  try {
    const resp = await fetch(`${STORAGE_BASE}/conversations/${encodeURIComponent(id)}`, {
      method: "DELETE",
    });
    if (!resp.ok) {
      throw new Error(`HTTP ${resp.status}`);
    }
    conversations = conversations.filter((c) => c.id !== id);
    if (activeConversation && activeConversation.id === id) {
      activeConversation = null;
      els.conversationTitle.textContent = "New Chat";
      renderMessages();
    }
    renderConversationList();
  } catch (err) {
    showError(`Failed to delete conversation: ${err.message}`);
  }
}

function escapeHtml(str) {
  return String(str)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function renderInlineMarkdown(rawLine) {
  const codeSlots = [];
  let text = rawLine.replace(/`([^`]+)`/g, (_m, code) => {
    const idx = codeSlots.length;
    codeSlots.push(`<code>${escapeHtml(code)}</code>`);
    return `\u0000CODE${idx}\u0000`;
  });

  text = escapeHtml(text);
  text = text.replace(/\*\*\*([^*]+)\*\*\*/g, "<strong><em>$1</em></strong>");
  text = text.replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>");
  text = text.replace(/__([^_]+)__/g, "<strong>$1</strong>");
  text = text.replace(/(^|[^*])\*([^*\n]+)\*(?!\*)/g, "$1<em>$2</em>");
  text = text.replace(/~~([^~]+)~~/g, "<del>$1</del>");

  text = text.replace(/\u0000CODE(\d+)\u0000/g, (_m, idx) => codeSlots[Number(idx)]);
  return text;
}

function renderMarkdownBlocks(src) {
  const codeBlocks = [];
  let text = String(src || "").replace(/\r\n?/g, "\n");

  // Extract fenced code blocks first so inner lines aren't parsed as markdown
  text = text.replace(/```([a-zA-Z0-9_-]*)\n([\s\S]*?)```/g, (_m, lang, code) => {
    const idx = codeBlocks.length;
    const cls = lang ? ` class="lang-${escapeHtml(lang)}"` : "";
    codeBlocks.push(`<pre><code${cls}>${escapeHtml(code.replace(/\n$/, ""))}</code></pre>`);
    return `\n\u0000BLOCK${idx}\u0000\n`;
  });

  const lines = text.split("\n");
  const out = [];
  let i = 0;

  function isTableDivider(line) {
    return /^\s*\|?\s*:?-{3,}:?\s*(\|\s*:?-{3,}:?\s*)+\|?\s*$/.test(line);
  }

  function splitTableRow(line) {
    return line
      .trim()
      .replace(/^\|/, "")
      .replace(/\|$/, "")
      .split("|")
      .map((cell) => cell.trim());
  }

  while (i < lines.length) {
    const line = lines[i];
    const trimmed = line.trim();

    if (!trimmed) {
      i++;
      continue;
    }

    const blockMatch = trimmed.match(/^\u0000BLOCK(\d+)\u0000$/);
    if (blockMatch) {
      out.push(codeBlocks[Number(blockMatch[1])]);
      i++;
      continue;
    }

    // Horizontal rule
    if (/^(-{3,}|\*{3,}|_{3,})$/.test(trimmed)) {
      out.push("<hr />");
      i++;
      continue;
    }

    // Heading (# .. ####)
    const headingMatch = trimmed.match(/^(#{1,4})\s+(.+)$/);
    if (headingMatch) {
      const level = headingMatch[1].length;
      out.push(`<h${level}>${renderInlineMarkdown(headingMatch[2])}</h${level}>`);
      i++;
      continue;
    }

    // Markdown table
    if (trimmed.includes("|") && i + 1 < lines.length && isTableDivider(lines[i + 1])) {
      const headers = splitTableRow(lines[i]);
      i += 2;
      const rows = [];
      while (i < lines.length && lines[i].trim() && lines[i].includes("|")) {
        rows.push(splitTableRow(lines[i]));
        i++;
      }
      const thead = `<thead><tr>${headers.map((h) => `<th>${renderInlineMarkdown(h)}</th>`).join("")}</tr></thead>`;
      const tbody = rows.length
        ? `<tbody>${rows.map((r) => `<tr>${r.map((c) => `<td>${renderInlineMarkdown(c)}</td>`).join("")}</tr>`).join("")}</tbody>`
        : "";
      out.push(`<table>${thead}${tbody}</table>`);
      continue;
    }

    // Blockquote
    if (/^>\s?/.test(trimmed)) {
      const quoteLines = [];
      while (i < lines.length && /^>\s?/.test(lines[i].trim())) {
        quoteLines.push(lines[i].trim().replace(/^>\s?/, ""));
        i++;
      }
      out.push(`<blockquote>${quoteLines.map(renderInlineMarkdown).join("<br />")}</blockquote>`);
      continue;
    }

    // Unordered list
    if (/^[-*+]\s+/.test(trimmed)) {
      const items = [];
      while (i < lines.length && /^\s*[-*+]\s+/.test(lines[i])) {
        const content = lines[i].replace(/^\s*[-*+]\s+/, "");
        items.push(`<li>${renderInlineMarkdown(content)}</li>`);
        i++;
      }
      out.push(`<ul>${items.join("")}</ul>`);
      continue;
    }

    // Ordered list
    if (/^\d+\.\s+/.test(trimmed)) {
      const items = [];
      while (i < lines.length && /^\s*\d+\.\s+/.test(lines[i])) {
        const content = lines[i].replace(/^\s*\d+\.\s+/, "");
        items.push(`<li>${renderInlineMarkdown(content)}</li>`);
        i++;
      }
      out.push(`<ol>${items.join("")}</ol>`);
      continue;
    }

    // Paragraph (collect consecutive plain lines)
    const paraLines = [];
    while (
      i < lines.length &&
      lines[i].trim() &&
      !/^\u0000BLOCK\d+\u0000$/.test(lines[i].trim()) &&
      !/^(-{3,}|\*{3,}|_{3,})$/.test(lines[i].trim()) &&
      !/^#{1,4}\s+/.test(lines[i].trim()) &&
      !/^>\s?/.test(lines[i].trim()) &&
      !/^\s*[-*+]\s+/.test(lines[i]) &&
      !/^\s*\d+\.\s+/.test(lines[i])
    ) {
      if (lines[i].includes("|") && i + 1 < lines.length && isTableDivider(lines[i + 1])) {
        break;
      }
      paraLines.push(renderInlineMarkdown(lines[i]));
      i++;
    }
    if (paraLines.length > 0) {
      out.push(`<p>${paraLines.join("<br />")}</p>`);
    }
  }

  return out.join("\n");
}

function splitThinkingAndAnswer(rawText) {
  const input = String(rawText || "");
  const thoughts = [];
  let remaining = input.replace(/<think>([\s\S]*?)<\/think>/gi, (_m, thought) => {
    const clean = thought.trim();
    if (clean) thoughts.push(clean);
    return "";
  });

  let thinkingInProgress = false;
  const openThinkIdx = remaining.search(/<think>/i);
  if (openThinkIdx !== -1) {
    thinkingInProgress = true;
    const activeThought = remaining.slice(openThinkIdx + 7).trim();
    if (activeThought) thoughts.push(activeThought);
    remaining = remaining.slice(0, openThinkIdx);
  }

  return {
    thinking: thoughts.join("\n\n"),
    answer: remaining,
    thinkingInProgress,
  };
}

function renderAssistantMarkdown(rawText, isStreaming = false) {
  const { thinking, answer, thinkingInProgress } = splitThinkingAndAnswer(rawText);
  let html = "";

  if (thinking) {
    const openAttr = thinkingInProgress ? " open" : "";
    const label = thinkingInProgress && isStreaming ? "Thinking..." : "Thought process";
    html += `<details class="thinking-block"${openAttr}><summary>${label}</summary><div class="thinking-content">${escapeHtml(thinking)}</div></details>`;
  }

  if (answer.trim()) {
    html += renderMarkdownBlocks(answer);
  }
  return html || (isStreaming ? '<p class="empty-state">Generating...</p>' : "");
}

function buildMessageElement(msg) {
  const div = document.createElement("div");
  div.className = `message ${msg.role === "user" ? "user" : "assistant"}`;

  const meta = document.createElement("div");
  meta.className = "message-meta";
  meta.textContent = msg.role === "user"
    ? "You"
    : msg.model
      ? `Assistant • ${msg.model}`
      : "Assistant";
  div.appendChild(meta);

  const body = document.createElement("div");
  body.className = "message-body";
  if (msg.role === "user") {
    body.textContent = msg.content;
  } else {
    body.innerHTML = renderAssistantMarkdown(msg.content, false);
  }
  div.appendChild(body);
  return { div, body };
}

function renderMessages() {
  els.chatMessages.innerHTML = "";
  const msgs = activeConversation && Array.isArray(activeConversation.messages)
    ? activeConversation.messages
    : [];

  if (msgs.length === 0) {
    const empty = document.createElement("div");
    empty.className = "empty-state";
    empty.textContent = "Send a message to start chatting.";
    els.chatMessages.appendChild(empty);
    return;
  }

  for (const msg of msgs) {
    const { div } = buildMessageElement(msg);
    els.chatMessages.appendChild(div);
  }

  els.chatMessages.scrollTop = els.chatMessages.scrollHeight;
}

function isContextOverflowError(errorPayload, rawText) {
  const errObj = errorPayload && errorPayload.error ? errorPayload.error : errorPayload;
  const type = errObj && typeof errObj.type === "string" ? errObj.type : "";
  const msg = errObj && typeof errObj.message === "string" ? errObj.message : rawText || "";
  return (
    type === "exceed_context_size_error" ||
    /exceeds the available context|context size|context window|n_ctx/i.test(msg)
  );
}

function extractErrorMessage(errorPayload, rawText, status) {
  const errObj = errorPayload && errorPayload.error ? errorPayload.error : errorPayload;
  if (errObj && typeof errObj.message === "string" && errObj.message.trim()) {
    return errObj.message.trim();
  }
  return rawText && rawText.trim() ? rawText.trim() : `HTTP ${status}`;
}

async function sendMessage() {
  const text = els.chatInput.value.trim();
  if (!text || isBusy) return;

  showError("");
  setBusy(true);
  els.chatInput.value = "";

  try {
    if (!activeConversation) {
      const autoTitle = text.length > 40 ? `${text.slice(0, 40)}...` : text;
      await createConversation(autoTitle);
    }

    const updated = await appendMessageToStorage(activeConversation.id, {
      role: "user",
      content: text,
      model: null,
    });

    // Auto carry-over: resend full stored conversation history on every turn.
    // Strip <think>...</think> scratchpad from prior assistant turns to save context tokens.
    // Explicitly guard empty-history case so messages is never empty.
    const storedHistory = (updated.messages || []).map((m) => ({
      role: m.role,
      content:
        m.role === "assistant"
          ? String(m.content || "").replace(/<think>[\s\S]*?<\/think>/gi, "").trim() || m.content
          : m.content,
    }));
    const fullHistory = storedHistory.length > 0
      ? storedHistory
      : [{ role: "user", content: text }];

    showStatus(`Generating reply with ${currentModel || "active model"}...`);

    const resp = await fetch("/v1/chat/completions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        model: currentModel || "default",
        messages: fullHistory,
        stream: true,
      }),
    });

    if (!resp.ok) {
      const rawText = await resp.text();
      let parsed = null;
      try {
        parsed = JSON.parse(rawText);
      } catch (_e) {
        // Not JSON
      }
      if (isContextOverflowError(parsed, rawText)) {
        showError(
          "Conversation too long for this model's context window — try Summarize first",
          true
        );
      } else {
        showError(`Completion failed: ${extractErrorMessage(parsed, rawText, resp.status)}`);
      }
      return;
    }

    const contentType = resp.headers.get("content-type") || "";
    let finalReply = "";
    let preserveThinkingOpen = null;

    if (resp.body && contentType.includes("text/event-stream")) {
      const { div: liveDiv, body: liveBody } = buildMessageElement({
        role: "assistant",
        content: "",
        model: currentModel || null,
      });
      liveBody.innerHTML = "";

      // Persistent DOM nodes so user toggling <details> is never overwritten by incoming tokens
      const thinkingDetails = document.createElement("details");
      thinkingDetails.className = "thinking-block";
      thinkingDetails.style.display = "none";
      const thinkingSummary = document.createElement("summary");
      thinkingSummary.textContent = "Thinking...";
      const thinkingContent = document.createElement("div");
      thinkingContent.className = "thinking-content";
      thinkingDetails.appendChild(thinkingSummary);
      thinkingDetails.appendChild(thinkingContent);

      const answerContainer = document.createElement("div");
      answerContainer.className = "answer-content";
      answerContainer.innerHTML = '<p class="empty-state">Generating...</p>';

      liveBody.appendChild(thinkingDetails);
      liveBody.appendChild(answerContainer);

      let userToggledThinking = false;
      let autoOpenedThinking = false;
      let autoCollapsedThinking = false;
      thinkingSummary.addEventListener("click", () => {
        userToggledThinking = true;
      });

      els.chatMessages.appendChild(liveDiv);
      els.chatMessages.scrollTop = els.chatMessages.scrollHeight;

      let reasoningText = "";
      let answerText = "";
      let renderScheduled = false;

      const composeLiveText = (streaming) => {
        if (reasoningText && !answerText.includes("<think>")) {
          if (streaming && !answerText) {
            return `<think>${reasoningText}`;
          }
          return `<think>${reasoningText}</think>\n${answerText}`;
        }
        return answerText;
      };

      const renderLive = (streaming) => {
        const nearBottom =
          els.chatMessages.scrollHeight - els.chatMessages.scrollTop - els.chatMessages.clientHeight < 120;
        const { thinking, answer, thinkingInProgress } = splitThinkingAndAnswer(
          composeLiveText(streaming)
        );

        if (thinking) {
          thinkingDetails.style.display = "";
          thinkingContent.textContent = thinking;
          thinkingSummary.textContent = thinkingInProgress && streaming ? "Thinking..." : "Thought process";
          if (!autoOpenedThinking) {
            autoOpenedThinking = true;
            if (!userToggledThinking) {
              thinkingDetails.open = true;
            }
          }
          if (!thinkingInProgress && !autoCollapsedThinking) {
            autoCollapsedThinking = true;
            if (!userToggledThinking) {
              thinkingDetails.open = false;
            }
          }
        }

        if (answer.trim()) {
          answerContainer.innerHTML = renderMarkdownBlocks(answer);
        } else if (!thinking && streaming) {
          answerContainer.innerHTML = '<p class="empty-state">Generating...</p>';
        } else {
          answerContainer.innerHTML = "";
        }

        if (nearBottom) {
          els.chatMessages.scrollTop = els.chatMessages.scrollHeight;
        }
      };

      const scheduleRender = (streaming) => {
        if (renderScheduled && streaming) return;
        renderScheduled = true;
        requestAnimationFrame(() => {
          renderScheduled = false;
          renderLive(streaming);
        });
      };

      const reader = resp.body.getReader();
      const decoder = new TextDecoder("utf-8");
      let sseBuffer = "";

      while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        sseBuffer += decoder.decode(value, { stream: true });
        const lines = sseBuffer.split("\n");
        sseBuffer = lines.pop() || "";

        for (const rawLine of lines) {
          const line = rawLine.trim();
          if (!line.startsWith("data:")) continue;
          const payload = line.slice(5).trim();
          if (!payload || payload === "[DONE]") continue;
          try {
            const chunk = JSON.parse(payload);
            const delta = chunk && chunk.choices && chunk.choices[0] && chunk.choices[0].delta;
            if (!delta) continue;
            if (typeof delta.reasoning_content === "string" && delta.reasoning_content) {
              reasoningText += delta.reasoning_content;
              scheduleRender(true);
            }
            if (typeof delta.content === "string" && delta.content) {
              answerText += delta.content;
              scheduleRender(true);
            }
          } catch (_e) {
            // Ignore malformed SSE fragment
          }
        }
      }

      if (userToggledThinking && autoOpenedThinking) {
        preserveThinkingOpen = thinkingDetails.open;
      }
      finalReply = composeLiveText(false).trim() || "(empty response)";
    } else {
      const completion = await resp.json();
      const msgObj =
        completion &&
        completion.choices &&
        completion.choices[0] &&
        completion.choices[0].message;
      const content = msgObj && msgObj.content ? msgObj.content.trim() : "";
      const reasoning = msgObj && msgObj.reasoning_content ? msgObj.reasoning_content.trim() : "";
      finalReply = reasoning
        ? `<think>${reasoning}</think>\n${content}`.trim()
        : content || "(empty response)";
    }

    await appendMessageToStorage(activeConversation.id, {
      role: "assistant",
      content: finalReply,
      model: currentModel || null,
    });

    if (preserveThinkingOpen !== null) {
      const lastMsgDetails = els.chatMessages.querySelector(".message.assistant:last-child details.thinking-block");
      if (lastMsgDetails) {
        lastMsgDetails.open = preserveThinkingOpen;
      }
    }
  } catch (err) {
    showError(`Failed to send message: ${err.message}`);
  } finally {
    showStatus("");
    setBusy(false);
    els.chatInput.focus();
  }
}

async function summarizeActiveConversation() {
  if (isBusy) return;
  if (!activeConversation || !activeConversation.messages || activeConversation.messages.length === 0) {
    showError("Nothing to summarize yet — send at least one message first.");
    return;
  }

  const originalTitle = activeConversation.title || "Untitled";
  const summaryMessages = [
    ...activeConversation.messages.map((m) => ({
      role: m.role,
      content: m.content,
    })),
    {
      role: "user",
      content: "Summarize this conversation concisely so it can be used as context for a different AI model.",
    },
  ];

  showError("");
  setBusy(true);
  showStatus(`Summarizing "${originalTitle}" with ${currentModel || "active model"}...`);

  try {
    const resp = await fetch("/v1/chat/completions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        model: currentModel || "default",
        messages: summaryMessages,
        stream: false,
      }),
    });

    if (!resp.ok) {
      const rawText = await resp.text();
      let parsed = null;
      try {
        parsed = JSON.parse(rawText);
      } catch (_e) {
        // Not JSON
      }
      if (isContextOverflowError(parsed, rawText)) {
        showError(
          "Conversation is too long to summarize in a single pass with this model's context window."
        );
      } else {
        showError(`Summarize failed: ${extractErrorMessage(parsed, rawText, resp.status)}`);
      }
      return;
    }

    const completion = await resp.json();
    const summaryText =
      completion &&
      completion.choices &&
      completion.choices[0] &&
      completion.choices[0].message &&
      completion.choices[0].message.content
        ? completion.choices[0].message.content.trim()
        : "(empty summary)";

    // Always create a NEW conversation so the original transcript is never overwritten or lost.
    const summaryConv = await createConversation(`Summary of ${originalTitle}`);
    await appendMessageToStorage(summaryConv.id, {
      role: "assistant",
      content: summaryText,
      model: currentModel || null,
    });
  } catch (err) {
    showError(`Failed to summarize conversation: ${err.message}`);
  } finally {
    showStatus("");
    setBusy(false);
  }
}

async function exportActiveConversation() {
  if (isBusy) return;
  if (!activeConversation) {
    showError("Select a conversation to export.");
    return;
  }

  showError("");
  try {
    const resp = await fetch(`${STORAGE_BASE}/conversations/${encodeURIComponent(activeConversation.id)}`);
    if (!resp.ok) {
      throw new Error(`HTTP ${resp.status}`);
    }
    const conversation = await resp.json();
    const safeName = (conversation.title || "conversation")
      .replace(/[^a-zA-Z0-9._-]+/g, "_")
      .replace(/^_+|_+$/g, "") || "conversation";

    const blob = new Blob([JSON.stringify(conversation, null, 2)], {
      type: "application/json",
    });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = `${safeName}.json`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
  } catch (err) {
    showError(`Failed to export conversation: ${err.message}`);
  }
}

// Event bindings
els.sidebarToggleBtn.addEventListener("click", () => {
  els.sidebar.classList.toggle("open");
});

els.modelPicker.addEventListener("change", (e) => {
  handleModelSwitch(e.target.value);
});

els.newConversationBtn.addEventListener("click", async () => {
  if (isBusy) return;
  showError("");
  try {
    await createConversation("New Chat");
    els.sidebar.classList.remove("open");
    els.chatInput.focus();
  } catch (err) {
    showError(err.message);
  }
});

els.sendBtn.addEventListener("click", sendMessage);
els.summarizeBtn.addEventListener("click", summarizeActiveConversation);
els.exportBtn.addEventListener("click", exportActiveConversation);

els.chatInput.addEventListener("keydown", (e) => {
  if (e.key === "Enter" && !e.shiftKey) {
    e.preventDefault();
    sendMessage();
  }
});

// Initialize
(async function init() {
  await Promise.all([loadModels(), loadConversations()]);
  if (conversations.length > 0 && !activeConversation) {
    await selectConversation(conversations[0].id);
  }
})();
