<template>
  <main class="page-shell conversation-page page-enter">
    <header class="page-topbar">
      <RouterLink class="brand-lockup" to="/">
        <BrandMascot />
        <div>
          <div class="brand-name">RelaMind</div>
          <div class="brand-caption">给思绪一点空间</div>
        </div>
      </RouterLink>
      <span class="topbar-date">{{ todayLabel }}</span>
    </header>

    <section class="conversation-heading">
      <div>
        <span class="eyebrow">今天的对话</span>
        <h1 class="display-title">今天，想从哪里聊起？</h1>
      </div>
      <span class="privacy-note"><span aria-hidden="true">✦</span> 慢慢说就好</span>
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
import BrandMascot from '../components/BrandMascot.vue'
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
  ? '从一段经历里，找回当时的自己。'
  : selectedMode.value === 'TASK' ? '让记录继续长出新的故事。' : '从一句话开始，也很好。')
const emptyDescription = computed(() => selectedMode.value === 'DIARY_REVIEW'
  ? '你可以问一个具体的问题，RelaMind 会尽量把回顾和记录证据连在一起。'
  : selectedMode.value === 'TASK'
    ? '说说你想整理、回顾或创作什么；需要导入报告时，可以去「创作」里添加。'
    : '不用把话想得很完整。今天的小事、一个心情，或者还没想明白的问题都可以。')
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
  display: flex;
  align-items: end;
  justify-content: space-between;
  gap: 16px;
  margin: 4px 4px 14px;
}

.conversation-heading h1 {
  margin: 8px 0 0;
  font-size: clamp(28px, 4vw, 38px);
}

.privacy-note {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding-bottom: 5px;
  color: var(--ink-faint);
  font-size: 12px;
}

.privacy-note span {
  color: var(--clay);
}

.conversation-surface {
  min-height: 0;
  flex: 1;
  display: flex;
  flex-direction: column;
  padding: 17px 19px 17px;
  background:
    radial-gradient(circle at 50% 5%, rgba(101, 86, 185, 0.12), transparent 28rem),
    rgba(17, 21, 38, 0.82);
  backdrop-filter: blur(18px) saturate(118%);
}

.mode-selector {
  flex: 0 0 auto;
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
  padding-bottom: 13px;
  border-bottom: 1px solid var(--line);
}

.mode-option {
  min-height: 58px;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 8px 10px;
  text-align: left;
  border: 1px solid transparent;
  border-radius: 16px;
  color: var(--ink-soft);
  background: rgba(28, 33, 54, 0.72);
  cursor: pointer;
  transition: border-color 160ms ease, background 160ms ease, color 160ms ease, transform 160ms ease;
}

.mode-option:hover:not(:disabled) {
  transform: translateY(-1px);
  border-color: rgba(170, 160, 255, 0.28);
  background: rgba(38, 43, 69, 0.94);
}

.mode-option.active {
  border-color: rgba(170, 160, 255, 0.44);
  color: #e7e1ff;
  background: linear-gradient(135deg, rgba(98, 83, 174, 0.36), rgba(40, 52, 82, 0.65));
}

.mode-option:disabled {
  opacity: 0.55;
  cursor: wait;
}

.mode-glyph {
  width: 31px;
  height: 31px;
  flex: 0 0 31px;
  display: grid;
  place-items: center;
  border-radius: 11px;
  color: #a9cfff;
  background: rgba(110, 137, 239, 0.15);
  padding: 2px;
}

.mode-option:nth-child(2) .mode-glyph { color: #ffbd9b; background: rgba(238, 149, 125, 0.15); }
.mode-option:nth-child(3) .mode-glyph { color: #d2c1ff; background: rgba(166, 140, 255, 0.16); }
.mode-option:nth-child(4) .mode-glyph { color: #8de4d5; background: rgba(91, 210, 190, 0.14); }

.mode-copy {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.mode-copy strong {
  overflow: hidden;
  color: var(--ink);
  font-size: 11px;
  font-weight: 700;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mode-copy small {
  overflow: hidden;
  color: var(--ink-faint);
  font-size: 9px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.mode-check {
  margin-left: auto;
  color: var(--moss);
  font-size: 12px;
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
    min-height: 49px;
    padding: 6px 8px;
  }

  .mode-glyph {
    width: 28px;
    height: 28px;
    flex-basis: 28px;
    font-size: 16px;
  }

  .mode-copy small {
    display: none;
  }

  .conversation-surface {
    padding: 12px;
    border-radius: 22px;
  }
}

@media (max-width: 450px) {
  .conversation-heading h1 {
    max-width: 245px;
    font-size: 27px;
    line-height: 1.2;
  }

  .privacy-note {
    align-self: flex-end;
    max-width: 70px;
    padding-bottom: 3px;
    font-size: 10px;
  }
}
</style>
