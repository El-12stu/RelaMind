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
        <span class="composer-hint">按 Enter 发送 · Shift + Enter 换行</span>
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
  scrollbar-color: rgba(101, 125, 93, 0.32) transparent;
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
  border: 1px solid rgba(170, 160, 255, 0.27);
  border-radius: 50%;
  background: rgba(119, 110, 207, 0.13);
  box-shadow: 0 0 0 8px rgba(124, 112, 224, 0.07), 0 12px 25px rgba(0, 0, 0, 0.28);
  backdrop-filter: blur(12px);
}

.chat-empty h2 {
  margin: 12px 0 7px;
  font-family: 'Playfair Display', 'Songti SC', Georgia, serif;
  font-size: clamp(24px, 3vw, 32px);
  font-weight: 500;
}

.chat-empty > p {
  max-width: 420px;
  margin: 0;
  color: var(--ink-soft);
  font-size: 13px;
  line-height: 1.8;
}

.suggestion-list {
  display: flex;
  justify-content: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 23px;
}

.suggestion-chip {
  min-height: 37px;
  padding: 0 13px;
  border: 1px solid var(--line);
  border-radius: 999px;
  color: var(--ink-soft);
  background: rgba(28, 33, 55, 0.8);
  font-size: 11px;
  cursor: pointer;
  transition: color 160ms ease, border-color 160ms ease, transform 160ms ease;
}

.suggestion-chip:hover {
  transform: translateY(-1px);
  border-color: rgba(117, 223, 198, 0.4);
  color: var(--moss);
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
  color: #ffd0ba;
  background: rgba(243, 154, 128, 0.17);
  font-family: inherit;
  font-size: 11px;
}

.message-card {
  max-width: min(78%, 625px);
  padding: 13px 16px 9px;
  border: 1px solid rgba(177, 184, 255, 0.13);
  border-radius: 5px 19px 19px;
  background: rgba(25, 30, 51, 0.95);
  box-shadow: 0 5px 18px rgba(0, 0, 0, 0.16);
}

.from-user .message-card {
  border-color: rgba(199, 188, 255, 0.22);
  border-radius: 19px 5px 19px 19px;
  color: #fbfaff;
  background: linear-gradient(135deg, #6557b2, #4d5997);
}

.message-copy {
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  font-size: 13px;
  line-height: 1.78;
}

.message-time {
  display: block;
  margin-top: 6px;
  color: var(--ink-faint);
  font-size: 9px;
  text-align: right;
}

.from-user .message-time {
  color: rgba(255, 253, 247, 0.68);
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
  padding: 12px 15px 11px;
  border: 1px solid rgba(177, 184, 255, 0.18);
  border-radius: 22px;
  background: rgba(17, 21, 38, 0.97);
  box-shadow: 0 11px 28px rgba(0, 0, 0, 0.31);
}

.composer textarea {
  width: 100%;
  min-height: 38px;
  max-height: 130px;
  display: block;
  resize: vertical;
  padding: 5px 3px;
  border: 0;
  outline: 0;
  color: var(--ink);
  background: transparent;
  font-size: 14px;
  line-height: 1.7;
}

.composer textarea::placeholder {
  color: #848ba5;
}

.composer-bottom {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.composer-hint {
  color: #838aa4;
  font-size: 10px;
}

.send-button {
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  border: 0;
  border-radius: 14px;
  color: white;
  background: linear-gradient(145deg, #75dfc6, #88c8f8);
  font-size: 22px;
  font-weight: 500;
  cursor: pointer;
  transition: background 160ms ease, transform 160ms ease, opacity 160ms ease;
}

.send-button:hover:not(:disabled) {
  transform: translateY(-1px);
  background: linear-gradient(145deg, #a2f1dc, #a7d9ff);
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

  .suggestion-chip {
    min-height: 34px;
    font-size: 10px;
  }

  .message-row {
    gap: 7px;
  }

  .message-card {
    max-width: 84%;
    padding: 11px 12px 8px;
  }

  .message-copy {
    font-size: 12px;
  }

  .composer {
    padding: 9px 11px;
    border-radius: 19px;
  }

  .composer-hint {
    font-size: 9px;
  }
}
</style>
