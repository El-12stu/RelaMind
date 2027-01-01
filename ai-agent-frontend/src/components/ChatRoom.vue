<template>
  <section class="chat-room" aria-label="对话内容">
    <div class="chat-messages" ref="messagesContainer" aria-live="polite">
      <div v-if="!messages.length" class="chat-empty">
        <div class="empty-orbit" aria-hidden="true"><BrandMascot :size="58" /></div>
        <span class="eyebrow">{{ emptyEyebrow }}</span>
        <h2>{{ emptyTitle }}</h2>
        <p>{{ emptyDescription }}</p>
        <div v-if="suggestions.length" class="suggestion-list">
          <button
            v-for="suggestion in suggestions"
            :key="suggestion"
            type="button"
            class="suggestion-chip"
            @click="emit('send-message', suggestion)"
          >
            {{ suggestion }} <span aria-hidden="true">↗</span>
          </button>
        </div>
      </div>

      <div v-for="(msg, index) in messages" :key="`${msg.time}-${index}`" class="message-row" :class="msg.isUser ? 'from-user' : 'from-assistant'">
        <BrandMascot v-if="!msg.isUser" class="message-mark" :size="30" />
        <article class="message-card">
          <div class="message-copy">{{ msg.content || (connectionStatus === 'connecting' ? '我在认真读你的话…' : '') }}</div>
          <div v-if="msg.files?.length" class="file-downloads">
            <div v-for="(file, fileIndex) in msg.files" :key="fileIndex" class="file-item">
              <span aria-hidden="true">↗</span>
              <span class="file-name">{{ file.fileName }}</span>
              <a :href="file.downloadUrl" :download="file.fileName">保存文件</a>
            </div>
          </div>
          <span v-if="connectionStatus === 'connecting' && index === messages.length - 1" class="stream-caret" aria-label="正在生成">●</span>
          <span class="message-time">{{ formatTime(msg.time) }}</span>
        </article>
        <div v-if="msg.isUser" class="user-mark" aria-hidden="true">我</div>
      </div>
    </div>

    <form class="composer" @submit.prevent="sendMessage">
      <label class="sr-only" for="chat-composer">写下你想说的话</label>
      <textarea
        id="chat-composer"
        v-model="inputMessage"
        rows="1"
        @keydown.enter.exact.prevent="sendMessage"
        :placeholder="placeholder"
        :disabled="connectionStatus === 'connecting'"
      ></textarea>
      <div class="composer-bottom">
        <button class="send-button" type="submit" :disabled="connectionStatus === 'connecting' || !inputMessage.trim()" aria-label="发送消息">
          <span aria-hidden="true">↑</span>
        </button>
      </div>
    </form>
  </section>
</template>

<script setup>
import { ref, nextTick, watch, onMounted } from 'vue'
import BrandMascot from './BrandMascot.vue'

const props = defineProps({
  messages: { type: Array, default: () => [] },
  connectionStatus: { type: String, default: 'disconnected' },
  placeholder: { type: String, default: '写下此刻想说的话…' },
  emptyEyebrow: { type: String, default: '从一句话开始' },
  emptyTitle: { type: String, default: '从一句话开始，也很好。' },
  emptyDescription: { type: String, default: '你可以随意说说今天，也可以从下面的灵感里挑一个。' },
  suggestions: { type: Array, default: () => [] }
})

const emit = defineEmits(['send-message'])
const inputMessage = ref('')
const messagesContainer = ref(null)

const sendMessage = () => {
  const text = inputMessage.value.trim()
  if (!text || props.connectionStatus === 'connecting') return
  emit('send-message', text)
  inputMessage.value = ''
}

const formatTime = timestamp => new Date(timestamp || Date.now()).toLocaleTimeString('zh-CN', {
  hour: '2-digit', minute: '2-digit'
})

const scrollToBottom = async () => {
  await nextTick()
  if (messagesContainer.value) messagesContainer.value.scrollTop = messagesContainer.value.scrollHeight
}

watch(() => props.messages.map(message => message.content).join('\u0000'), scrollToBottom)
onMounted(scrollToBottom)
</script>

<style scoped>
.chat-room {
  min-height: 0;
  height: 100%;
  display: flex;
  flex-direction: column;
}

.chat-messages {
  min-height: 220px;
  flex: 1;
  overflow-y: auto;
  padding: 22px clamp(5px, 2.5vw, 28px) 24px;
  scrollbar-color: rgba(166, 228, 184, 0.3) transparent;
  scrollbar-width: thin;
}

.chat-empty {
  max-width: 610px;
  min-height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  margin: 0 auto;
  padding: 27px 12px 36px;
  text-align: center;
}

.empty-orbit {
  width: 66px;
  height: 66px;
  display: grid;
  place-items: center;
  margin-bottom: 19px;
  border: 1px solid var(--line);
  border-radius: 16px 16px 16px 5px;
  background: var(--paper-deep);
}

.chat-empty h2 {
  margin: 12px 0 7px;
  font-size: 26px;
  font-weight: 650;
}

.chat-empty > p {
  max-width: 420px;
  margin: 0;
  color: var(--ink-soft);
  font-size: 15px;
  line-height: 1.65;
}

.suggestion-list {
  display: flex;
  justify-content: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 23px;
}

.suggestion-chip {
  min-height: 44px;
  padding: 0 14px;
  border: 1px solid var(--line);
  border-radius: 8px;
  color: var(--ink-soft);
  background: var(--paper-deep);
  font-size: 13px;
  cursor: pointer;
  transition: color 150ms ease, border-color 150ms ease, background 150ms ease;
}

.suggestion-chip:hover {
  border-color: var(--moss);
  color: var(--moss);
  background: var(--paper-light);
}

.suggestion-chip span {
  margin-left: 5px;
  color: var(--moss);
}

.message-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  margin: 0 auto 17px;
  max-width: 760px;
  animation: row-in 220ms ease-out both;
}

.from-user {
  justify-content: flex-end;
}

.user-mark {
  width: 30px;
  height: 30px;
  flex: 0 0 30px;
  display: grid;
  place-items: center;
}

.message-mark {
  margin-top: 1px;
}

.user-mark {
  border-radius: 50%;
  color: #20271f;
  background: var(--clay);
  font-family: inherit;
  font-size: 12px;
}

.message-card {
  max-width: min(78%, 625px);
  padding: 13px 16px 9px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: var(--paper-deep);
}

.from-user .message-card {
  border-color: var(--moss);
  color: #17221a;
  background: var(--moss);
}

.message-copy {
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  font-size: 15px;
  line-height: 1.65;
}

.message-time {
  display: block;
  margin-top: 6px;
  color: var(--ink-faint);
  font-size: 12px;
  text-align: right;
}

.from-user .message-time {
  color: rgba(23, 34, 26, 0.72);
}

.stream-caret {
  display: inline-block;
  margin-left: 5px;
  color: var(--clay);
  font-size: 8px;
  animation: breathe 950ms ease-in-out infinite alternate;
}

.file-downloads {
  margin-top: 10px;
}

.file-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 10px;
  border: 1px solid var(--line);
  border-radius: 12px;
  font-size: 11px;
}

.file-name {
  flex: 1;
}

.file-item a {
  color: var(--moss);
  text-decoration: underline;
}

.composer {
  flex: 0 0 auto;
  margin: 0 auto;
  width: min(100%, 800px);
  padding: 8px 9px 8px 15px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: var(--paper-deep);
}

.composer textarea {
  width: 100%;
  min-height: 44px;
  max-height: 130px;
  display: block;
  resize: vertical;
  padding: 5px 3px;
  border: 0;
  outline: 0;
  color: var(--ink);
  background: transparent;
  font-size: 16px;
  line-height: 1.7;
}

.composer textarea::placeholder {
  color: var(--ink-faint);
}

.composer-bottom {
  display: flex;
  align-items: center;
  justify-content: flex-end;
}

.send-button {
  width: 44px;
  height: 44px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: 8px;
  color: #17221a;
  background: var(--moss);
  font-size: 22px;
  font-weight: 500;
  cursor: pointer;
  transition: background 150ms ease, opacity 150ms ease;
}

.send-button:hover:not(:disabled) {
  background: #b9efc8;
}

.send-button:disabled {
  opacity: 0.38;
  cursor: not-allowed;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  padding: 0;
  overflow: hidden;
  clip: rect(0, 0, 0, 0);
  white-space: nowrap;
  border: 0;
}

@keyframes row-in {
  from { opacity: 0; transform: translateY(5px); }
  to { opacity: 1; transform: translateY(0); }
}

@keyframes breathe {
  to { opacity: 0.3; }
}

@media (max-width: 600px) {
  .chat-messages {
    padding: 14px 3px 17px;
  }

  .chat-empty {
    padding-top: 18px;
  }

  .chat-empty h2 {
    font-size: 25px;
  }

  .suggestion-list {
    gap: 6px;
    margin-top: 19px;
  }

  .message-row {
    gap: 7px;
  }

  .message-card {
    max-width: 84%;
    padding: 11px 12px 8px;
  }

  .message-copy {
    font-size: 14px;
  }

  .composer {
    padding: 6px 7px 6px 11px;
  }
}
</style>
