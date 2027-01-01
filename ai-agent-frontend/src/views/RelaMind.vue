<template>
  <main class="page-shell conversation-page page-enter">
    <header class="page-topbar">
      <span class="page-section-name">对话</span>
      <span class="topbar-date">{{ todayLabel }}</span>
    </header>

    <section class="conversation-heading">
      <h1 class="display-title">现在想聊什么？</h1>
    </section>

    <section class="conversation-surface surface-card">
      <div class="mode-selector" aria-label="选择本轮对话方式">
        <button
          v-for="mode in chatModes"
          :key="mode.value"
          type="button"
          class="mode-option"
          :class="{ active: selectedMode === mode.value }"
          :aria-pressed="selectedMode === mode.value"
          :disabled="connectionStatus === 'connecting'"
          @click="selectedMode = mode.value"
        >
          <FeatureDoodle class="mode-glyph" :kind="mode.kind" />
          <span class="mode-copy">
            <strong>{{ mode.label }}</strong>
            <small>{{ mode.description }}</small>
          </span>
          <span v-if="selectedMode === mode.value" class="mode-check" aria-hidden="true">✓</span>
        </button>
      </div>
      <RouterLink v-if="taskId" class="text-button" :to="{ path: '/super-agent', query: { task: taskId } }">
        查看创作任务 ↗
      </RouterLink>

      <ChatRoom
        class="conversation-chat"
        :messages="messages"
        :connection-status="connectionStatus"
        :placeholder="composerPlaceholder"
        :empty-eyebrow="emptyEyebrow"
        :empty-title="emptyTitle"
        :empty-description="emptyDescription"
        :suggestions="suggestions"
        @send-message="sendMessage"
      />
    </section>

    <BottomNavigation />
  </main>
</template>

<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import { useHead } from '@vueuse/head'
import ChatRoom from '../components/ChatRoom.vue'
import FeatureDoodle from '../components/FeatureDoodle.vue'
import BottomNavigation from '../components/BottomNavigation.vue'
import { chatWithRelaMind } from '../api'

useHead({
  title: '智能对话 · RelaMind',
  meta: [{ name: 'description', content: '和 RelaMind 聊聊当下，也回望自己的成长记录。' }]
})

const messages = ref([])
const connectionStatus = ref('disconnected')
const selectedMode = ref('AUTO')
const taskId = ref('')
const chatId = `relamind_${Math.random().toString(36).slice(2, 10)}_${Date.now()}`
const todayLabel = computed(() => new Intl.DateTimeFormat('zh-CN', {
  month: 'long', day: 'numeric', weekday: 'long'
}).format(new Date()))
const chatModes = [
  { value: 'AUTO', kind: 'auto', label: '自动选择', description: '我来帮你挑' },
  { value: 'CHAT', kind: 'chat', label: '随心聊聊', description: '说说眼前的事' },
  { value: 'DIARY_REVIEW', kind: 'review', label: '回望日记', description: '找回过去的片段' },
  { value: 'TASK', kind: 'create', label: '一起创作', description: '整理资料与故事' }
]
const selectedModeInfo = computed(() => chatModes.find(mode => mode.value === selectedMode.value) || chatModes[0])
const composerPlaceholder = computed(() => selectedMode.value === 'TASK'
  ? '描述你想完成的个人回顾或创作…'
  : '写下此刻想说的话…')
const emptyEyebrow = computed(() => selectedMode.value === 'DIARY_REVIEW'
  ? '回望一点点'
  : selectedMode.value === 'TASK' ? '一起做点什么' : '从一句话开始')
const emptyTitle = computed(() => selectedMode.value === 'DIARY_REVIEW'
  ? '回望一段经历'
  : selectedMode.value === 'TASK' ? '从记录开始创作' : '从一句话开始')
const emptyDescription = computed(() => selectedMode.value === 'DIARY_REVIEW'
  ? '问问过去的自己，最近有什么变化。'
  : selectedMode.value === 'TASK'
    ? '整理一段经历，或把它变成新的故事。'
    : '说说今天，或任何留在心里的事。')
const suggestions = computed(() => selectedMode.value === 'DIARY_REVIEW'
  ? ['最近什么事情让我更有能量？', '我在什么时候最容易感到安心？']
  : selectedMode.value === 'TASK'
    ? ['帮我从最近的记录里整理一个成长主题', '把这段经历整理成一段短片脚本']
    : ['今天有一件小事，我一直记着。', '最近我好像在慢慢改变。'])

let eventSource = null

const sendMessage = message => {
  if (!message?.trim()) return
  messages.value.push({ content: message.trim(), isUser: true, time: Date.now() })
  if (eventSource) eventSource.close()

  const aiMessageIndex = messages.value.length
  messages.value.push({ content: '', isUser: false, time: Date.now() })
  connectionStatus.value = 'connecting'
  let receivedDone = false
  eventSource = chatWithRelaMind(message.trim(), chatId, selectedMode.value)
  eventSource.ontask = id => {
    taskId.value = id
    messages.value[aiMessageIndex].content = '回顾任务已提交，可以在创作页查看。'
  }

  eventSource.onmessage = ({ data }) => {
    if (data === '[DONE]') {
      receivedDone = true
      connectionStatus.value = 'disconnected'
      eventSource?.close()
      return
    }
    if (data && messages.value[aiMessageIndex]) messages.value[aiMessageIndex].content += data
  }

  eventSource.onerror = () => {
    const answer = messages.value[aiMessageIndex]
    if (receivedDone || answer?.content.trim()) {
      connectionStatus.value = 'disconnected'
    } else {
      connectionStatus.value = 'error'
      if (answer) answer.content = '这次没有连接成功。请检查后端服务后再试一次。'
    }
    eventSource?.close()
  }
}

onBeforeUnmount(() => eventSource?.close())
</script>

<style scoped>
.conversation-page {
  height: 100dvh;
  min-height: 560px;
  display: flex;
  flex-direction: column;
}

.conversation-heading {
  margin: 8px 0 13px;
}

.conversation-heading h1 {
  margin: 0;
  font-size: 30px;
}

.conversation-surface {
  min-height: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  padding: 16px;
  border-radius: 8px;
  background: var(--paper-light);
}

.mode-selector {
  flex: 0 0 auto;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 6px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--line);
}

.mode-option {
  min-height: 56px;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 7px 9px;
  text-align: left;
  border: 1px solid var(--line);
  border-radius: 8px;
  color: var(--ink-soft);
  background: var(--paper-deep);
  cursor: pointer;
  transition: border-color 160ms ease, background 160ms ease, color 160ms ease, transform 160ms ease;
}

.mode-option:hover:not(:disabled) {
  border-color: rgba(166, 228, 184, 0.44);
  background: #2a352d;
}

.mode-option.active {
  border-color: var(--moss);
  color: var(--ink);
  background: var(--moss-soft);
}

.mode-option:disabled {
  opacity: 0.55;
  cursor: wait;
}

.mode-glyph {
  width: 34px;
  height: 34px;
  flex: 0 0 34px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  padding: 1px;
}

.mode-option:nth-child(1) .mode-glyph { background: rgba(196, 190, 245, 0.12); }
.mode-option:nth-child(2) .mode-glyph { background: var(--clay-soft); }
.mode-option:nth-child(3) .mode-glyph { background: var(--moss-soft); }
.mode-option:nth-child(4) .mode-glyph { background: rgba(241, 210, 139, 0.12); }

.mode-copy {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.mode-copy strong {
  overflow: hidden;
  color: var(--ink);
  font-size: 13px;
  font-weight: 700;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mode-copy small {
  overflow: hidden;
  color: var(--ink-soft);
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mode-check {
  margin-left: auto;
  color: var(--moss);
  font-size: 13px;
}

.conversation-chat {
  flex: 1;
  min-height: 0;
  padding-top: 3px;
}

@media (max-width: 760px) {
  .conversation-page {
    padding-left: 16px;
    padding-right: 16px;
  }

  .conversation-heading {
    margin-top: 2px;
  }

  .mode-selector {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 6px;
    padding-bottom: 10px;
  }

  .mode-option {
    min-height: 52px;
    padding: 6px 8px;
  }

  .mode-glyph {
    width: 32px;
    height: 32px;
    flex-basis: 32px;
  }

  .mode-copy small {
    display: none;
  }

  .conversation-surface {
    padding: 10px;
  }
}

@media (max-width: 450px) {
  .conversation-heading h1 {
    max-width: none;
    font-size: 25px;
    line-height: 1.2;
  }
}
</style>
