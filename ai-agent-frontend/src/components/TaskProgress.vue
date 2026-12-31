<template>
  <section class="task-progress" v-if="task || error" aria-label="任务进度">
    <p v-if="error" role="alert">{{ error }}</p>
    <template v-if="task">
      <div class="task-heading">
        <strong>{{ labels[task.status] }}</strong>
        <button v-if="canCancel" class="text-button" type="button" :disabled="busy" @click="cancel">停止</button>
      </div>
      <p v-if="latestEvent && !finished">{{ latestEvent }}</p>
      <p v-if="task.status === 'OUTCOME_UNKNOWN'">视频服务可能已收到请求。核对供应商结果后再决定是否重做。</p>
      <template v-if="task.preview">
        <h3>{{ task.preview.title }}</h3>
        <ol><li v-for="(scene, index) in task.preview.scenes" :key="index">{{ scene }}</li></ol>
        <button v-if="task.status === 'AWAITING_APPROVAL'" type="button" class="primary-button"
                :disabled="busy" @click="approve">确认分镜并生成短片</button>
        <template v-if="task.kind === 'MEMORY_VIDEO' && task.status === 'SUCCEEDED'">
          <video :src="taskVideoUrl(task.id)" controls playsinline preload="metadata"></video>
          <a class="download-video" :href="taskVideoUrl(task.id)" download="RelaMind-memory-film.mp4">保存短片</a>
        </template>
      </template>
      <template v-if="task.review">
        <p class="task-answer">{{ task.review.answer }}</p>
        <details v-for="source in task.review.evidence" :key="source.id">
          <summary>{{ source.date || source.label }}</summary>
          <p>{{ source.excerpt }}</p>
          <RouterLink v-if="source.diaryId" :to="{ path: '/diary', query: { entry: source.diaryId } }">打开日记 ↗</RouterLink>
        </details>
        <form v-if="allowFollowup" class="followup" @submit.prevent="followup">
          <input v-model="question" maxlength="1000" placeholder="继续追问" aria-label="继续追问" />
          <button class="secondary-button" :disabled="!question.trim()" type="submit">发送</button>
        </form>
      </template>
    </template>
  </section>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { approveTask, cancelTask, getTask, taskVideoUrl, watchTask } from '../api'

const props = defineProps({ id: { type: String, required: true }, allowFollowup: Boolean })
const emit = defineEmits(['followup'])
const task = ref(null)
const error = ref('')
const busy = ref(false)
const latestEvent = ref('')
const submitted = ref(false)
const question = ref('')
let stream
const labels = {
  QUEUED: '排队中', RUNNING: '进行中', AWAITING_APPROVAL: '分镜待确认',
  SUCCEEDED: '已完成', FAILED: '未完成', CANCELLED: '已停止', OUTCOME_UNKNOWN: '结果待核对'
}
const terminal = new Set(['SUCCEEDED', 'FAILED', 'CANCELLED', 'OUTCOME_UNKNOWN'])
const finished = computed(() => terminal.has(task.value?.status))
const canCancel = computed(() => !submitted.value && ['QUEUED', 'RUNNING', 'AWAITING_APPROVAL'].includes(task.value?.status))

const refresh = async id => {
  const result = await getTask(id)
  if (id !== props.id) return
  task.value = result
  if (terminal.has(result.status)) stream?.close()
}

watch(() => props.id, async id => {
  stream?.close()
  task.value = null
  error.value = ''
  latestEvent.value = ''
  submitted.value = false
  try {
    await refresh(id)
    if (id !== props.id || finished.value) return
    stream = watchTask(id)
    stream.onmessage = async event => {
      if (id !== props.id) return
      const { type, message } = JSON.parse(event.data)
      latestEvent.value = message
      if (type === 'video.submitted') submitted.value = true
      try {
        await refresh(id)
      } catch {
        error.value = '暂时无法刷新任务状态。'
      }
    }
    stream.onerror = () => refresh(id).catch(() => {})
  } catch {
    error.value = '无法读取这项任务。'
  }
}, { immediate: true })
onBeforeUnmount(() => stream?.close())

const change = async action => {
  busy.value = true
  error.value = ''
  try {
    task.value = await action()
  } catch {
    error.value = '任务状态已变化，请刷新后再试。'
  } finally {
    busy.value = false
  }
}
const approve = () => change(() => approveTask(props.id, task.value.preview.version))
const cancel = () => change(() => cancelTask(props.id))
const followup = () => {
  if (!question.value.trim()) return
  emit('followup', { question: question.value.trim(), previousTaskId: props.id })
  question.value = ''
}
</script>

<style scoped>
.task-progress { padding-block: 1rem; min-width: 0; overflow-wrap: anywhere; }
.task-heading, .followup { display: flex; align-items: center; justify-content: space-between; gap: .75rem; }
.task-progress video { display: block; width: 100%; max-height: 30rem; margin-block: .75rem; }
.task-answer, .task-progress details p { white-space: pre-wrap; line-height: 1.65; }
.task-progress details { border-top: 1px solid var(--line, #555); padding: .5rem 0; }
.task-progress summary { cursor: pointer; }
.task-progress li + li { margin-top: .35rem; }
.followup { margin-top: .75rem; }
.followup input { min-width: 0; flex: 1; padding: .65rem; }
</style>
