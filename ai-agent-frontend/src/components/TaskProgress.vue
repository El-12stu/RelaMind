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
        <section v-if="timeline" class="activity-timeline" aria-label="运动时间线">
          <h3>运动时间线</h3>
          <p>{{ timeline.from }} 至 {{ timeline.to }} · {{ timeline.sourceName }}</p>
          <p>{{ timeline.days.length }} 天有运动记录 · {{ minutes }} 分钟 · {{ overlap }} 天有同日日记</p>
          <details v-for="day in timeline.days.slice(0, visibleDays)" :key="day.date">
            <summary>{{ day.date }} · {{ day.durationMinutes }} 分钟 · {{ day.diaryId ? '有同日日记' : '无同日日记' }}</summary>
            <ul>
              <li v-for="record in day.records" :key="record.number">
                {{ record.activity }} · {{ record.durationMinutes }} 分钟 <small>记录 #{{ record.number }}</small>
              </li>
            </ul>
            <RouterLink v-if="day.diaryId" :to="{ path: '/diary', query: { entry: day.diaryId } }">打开当日日记 ↗</RouterLink>
          </details>
          <button v-if="visibleDays < timeline.days.length" type="button" class="secondary-button timeline-more"
                  @click="visibleDays += 10">再显示 {{ Math.min(10, timeline.days.length - visibleDays) }} 天</button>
        </section>
        <p class="task-answer">{{ task.review.answer }}</p>
        <details v-for="source in task.review.evidence" :key="source.id">
          <summary>{{ source.date ? `${source.date} · ${source.label}` : source.label }}</summary>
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
const visibleDays = ref(10)
const timeline = computed(() => task.value?.review?.activityTimeline)
const minutes = computed(() => timeline.value?.days.reduce((total, day) => total + day.durationMinutes, 0))
const overlap = computed(() => timeline.value?.days.filter(day => day.diaryId).length)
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
  visibleDays.value = 10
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
.activity-timeline { margin: .8rem 0 1rem; padding-bottom: .75rem; border-bottom: 1px solid var(--line, #555); }
.activity-timeline h3 { margin-bottom: .35rem; }
.activity-timeline p { margin-block: .35rem; color: var(--ink-soft); font-size: .85rem; }
.activity-timeline small { color: var(--ink-faint); }
.timeline-more { margin-top: .5rem; padding: .4rem .75rem; }
</style>
