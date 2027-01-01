<template>
  <main class="page-shell studio-page page-enter">
    <header class="page-topbar">
      <span class="page-section-name">创作</span>
      <span class="page-date">{{ todayLabel }}</span>
    </header>

    <div class="studio-tabs" aria-label="创作方式">
      <button
        type="button"
        class="studio-tab"
        :class="{ active: studioMode === 'film' }"
        :aria-pressed="studioMode === 'film'"
        @click="studioMode = 'film'"
      >
        <FeatureDoodle class="studio-tab-icon" kind="create" />
        <span>回忆短片</span>
      </button>
      <button
        type="button"
        class="studio-tab"
        :class="{ active: studioMode === 'sources' }"
        :aria-pressed="studioMode === 'sources'"
        @click="studioMode = 'sources'"
      >
        <FeatureDoodle class="studio-tab-icon" kind="diary" />
        <span>生活资料</span>
      </button>
    </div>

    <section v-if="recentTasks.length || activeTask" class="studio-panel surface-card" aria-label="最近任务">
      <h2>最近任务</h2>
      <div class="range-options">
        <button v-for="(task, index) in recentTasks" :key="task.id" type="button"
                :class="{ selected: activeTask === String(task.id) }"
                :aria-pressed="activeTask === String(task.id)" @click="openTask(task.id)">
          {{ task.kind === 'MEMORY_VIDEO' ? '短片' : '回顾' }} {{ recentTasks.length - index }}
        </button>
      </div>
      <TaskProgress v-if="activeTask" :key="activeTask" :id="activeTask"
                    :allow-followup="sourceProcessingConfirmed" @followup="continueSourceAnalysis" />
    </section>

    <section id="memory-film" v-show="studioMode === 'film'" class="studio-panel surface-card">
      <div class="panel-heading">
        <div>
          <span class="eyebrow">回忆短片</span>
          <h2 class="display-title">把一段日子做成短片</h2>
          <p>选时间范围和画面风格。</p>
        </div>
      </div>

      <div class="creator-grid">
        <div class="creator-controls">
          <fieldset class="control-group">
            <legend>回望的时间</legend>
            <div class="range-options">
              <button
                v-for="range in memoryRanges"
                :key="range.value"
                type="button"
                :class="{ selected: selectedRange === range.value }"
              :aria-pressed="selectedRange === range.value"
                @click="selectedRange = range.value"
              >{{ range.label }}</button>
            </div>
          </fieldset>

          <fieldset class="control-group">
            <legend>画面的气质</legend>
            <div class="style-options">
              <button
                v-for="style in visualStyles"
                :key="style.value"
                type="button"
                class="style-option"
                :class="[`style-${style.value}`, { selected: selectedStyle === style.value }]"
                :aria-pressed="selectedStyle === style.value"
                @click="selectedStyle = style.value"
              >
                <span class="style-preview" aria-hidden="true"><i></i><b></b></span>
                <span><strong>{{ style.label }}</strong><small>{{ style.caption }}</small></span>
              </button>
            </div>
          </fieldset>

          <label class="direction-label" for="video-direction">想让这段回忆停留在哪里？ <span>可选</span></label>
          <textarea
            id="video-direction"
            v-model="videoDirection"
            rows="2"
            maxlength="500"
            placeholder="比如：想看看这一年里，我是怎么重新找回生活节奏的。"
          ></textarea>

          <div class="material-summary">
            <div class="material-symbol" aria-hidden="true">✎</div>
            <div>
              <strong>{{ selectedMomentCount }} 篇日记会进入素材选择</strong>
              <span>{{ rangeDescription }} · 时间范围较长时会均匀抽取最多 20 篇</span>
            </div>
            <button type="button" class="text-button" @click="loadDiaries" :disabled="isLoadingDiaries">
              {{ isLoadingDiaries ? '读取中…' : '刷新' }}
            </button>
          </div>
          <p v-if="diaryError" class="inline-error">{{ diaryError }}</p>

          <label class="consent-row">
            <input v-model="externalProcessingConfirmed" type="checkbox" />
            <span>
              我同意将所选资料发送给聊天模型生成分镜。分镜确认后，才会将画面描述发送给 Gemini 视频服务。
            </span>
          </label>

          <div class="video-actions">
            <button
              type="button"
              class="primary-button"
              :disabled="!canGenerateVideo || isGeneratingVideo"
              @click="createMemoryVideo"
            >
              <span aria-hidden="true">{{ isGeneratingVideo ? '◌' : '✳' }}</span>
              {{ isGeneratingVideo ? '正在提交…' : '准备短片分镜' }}
            </button>
            <span class="provider-status" :class="{ ready: videoStatus?.configured }">
              <i></i>
              {{ videoStatus?.configured ? `视频服务已连接 · ${videoStatus.model}` : '视频服务未配置' }}
            </span>
          </div>
          <p v-if="videoStatusError" class="inline-error">{{ videoStatusError }}</p>
          <p v-else-if="!videoStatus?.configured" class="provider-help">
            启用视频生成需要在后端配置 <code>GEMINI_API_KEY</code>。当前仍可导入资料并用创作助手整理分镜。
          </p>
          <p v-if="videoError" class="inline-error">{{ videoError }}</p>
        </div>

        <div class="film-preview">
          <div class="preview-placeholder">
            <div class="preview-window">
              <div class="preview-landscape">
                <span class="preview-moon"></span>
                <span class="preview-hill hill-a"></span>
                <span class="preview-hill hill-b"></span>
              </div>
              <span class="preview-play" aria-hidden="true">▶</span>
              <span class="preview-label">你的故事</span>
            </div>
            <strong>记忆短片</strong>
          </div>
        </div>
      </div>
    </section>

    <section id="source-import" v-show="studioMode === 'sources'" class="studio-panel source-panel surface-card">
      <div class="panel-heading">
        <div>
          <span class="eyebrow">生活资料</span>
          <h2 class="display-title">和日记放在一起回顾</h2>
          <p>导入报告、账单或运动记录。</p>
        </div>
      </div>

      <div class="import-layout">
        <div class="import-column">
          <input
            ref="fileInput"
            class="file-input"
            type="file"
            accept=".pdf,.txt,.md,.csv,.json,application/pdf,text/plain,text/markdown,text/csv,application/json"
            multiple
            @change="handleFiles"
          />
          <button type="button" class="dropzone" @click="fileInput?.click()" :disabled="isReadingFiles">
            <span class="upload-mark" aria-hidden="true">{{ isReadingFiles ? '◌' : '＋' }}</span>
            <strong>{{ isReadingFiles ? '正在本地读取文件…' : '添加年度报告或账单' }}</strong>
            <span>PDF、CSV、JSON、TXT、Markdown · 最多 5 份</span>
            <small>文件在浏览器里解析，不会在选择时上传。</small>
          </button>
          <p v-if="fileError" class="inline-error">{{ fileError }}</p>

          <div v-if="importedSources.length" class="imported-list">
            <article v-for="(source, index) in importedSources" :key="`${source.name}-${index}`" class="imported-card">
              <span class="document-icon" aria-hidden="true">{{ source.kind === 'PDF' ? '▤' : '≡' }}</span>
              <div class="imported-info">
                <strong>{{ source.name }}</strong>
                <span>{{ source.kind }} · {{ source.text.length.toLocaleString() }} 字可提取文本</span>
              </div>
              <button type="button" class="remove-source" :aria-label="`移除 ${source.name}`" @click="removeSource(index)">×</button>
            </article>
          </div>
          <p class="import-footnote">仅支持可选中文本的 PDF。启动任务后，所选文本临时存于任务中，处理完成后清除输入。</p>
          <fieldset class="control-group activity-import">
            <legend>运动记录 · 按日对照</legend>
            <div class="activity-file">
              <label class="secondary-button activity-picker">
                <span aria-hidden="true">＋</span> {{ activityCsv ? '更换运动 CSV' : '添加运动 CSV' }}
                <input type="file" accept=".csv,text/csv" aria-label="添加运动 CSV" :disabled="readingActivity" @change="readActivityCsv" />
              </label>
              <a class="text-button" :href="activitySample" download="activity-sample.csv">下载示例 ↗</a>
            </div>
            <p v-if="activityCsv" class="activity-selection">
              <span>{{ activityCsv.name }}</span>
              <button type="button" class="remove-source" aria-label="移除运动 CSV" @click="removeActivityCsv">×</button>
            </p>
            <p v-if="activityError" class="inline-error" role="alert">{{ activityError }}</p>
          </fieldset>
        </div>

        <div class="source-analysis">
          <fieldset class="control-group">
            <legend>回顾日期范围 <span class="import-footnote">{{ activityCsv ? '留空按 CSV 日期' : '可选' }}</span></legend>
            <div class="review-dates">
              <label>开始日期<input v-model="reviewFrom" type="date" :max="reviewTo || undefined" /></label>
              <label>结束日期<input v-model="reviewTo" type="date" :min="reviewFrom || undefined" /></label>
            </div>
          </fieldset>
          <label class="direction-label" for="source-question">你想把这些资料和日记放在一起看什么？</label>
          <textarea
            id="source-question"
            v-model="sourceQuestion"
            rows="3"
            maxlength="1000"
            placeholder="例如：把今年的运动报告和相关日记放在一起，看看什么事情让我更容易坚持。"
          ></textarea>
          <label class="consent-row source-consent">
            <input v-model="sourceProcessingConfirmed" type="checkbox" />
            <span>我同意将导入资料及范围内需要的日记摘录用于当前 AI 模型分析。所选证据和时间线会随任务结果保存。</span>
          </label>
          <button
            type="button"
            class="secondary-button analyze-button"
            :disabled="!canAnalyzeSources || submittingReview"
            @click="analyzeSources"
          >
            <span aria-hidden="true">↗</span> 开始交叉回顾
          </button>
        </div>
      </div>

      <p v-if="reviewError" class="inline-error">{{ reviewError }}</p>
    </section>

    <BottomNavigation />
  </main>
</template>

<script setup>
import { computed, nextTick, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useHead } from '@vueuse/head'
import BottomNavigation from '../components/BottomNavigation.vue'
import FeatureDoodle from '../components/FeatureDoodle.vue'
import TaskProgress from '../components/TaskProgress.vue'
import {
  createTask,
  getMemoryVideoStatus,
  listDiaries,
  listTasks
} from '../api'

useHead({
  title: '记忆创作室 · RelaMind',
  meta: [{ name: 'description', content: '把个人日记和经你选择的生活资料，整理成回忆与故事。' }]
})

const memoryRanges = [
  { value: 'today', label: '今天' },
  { value: '7d', label: '近 7 天' },
  { value: '30d', label: '近 30 天' },
  { value: '6m', label: '近半年' },
  { value: 'year', label: '今年' },
  { value: 'all', label: '全部记录' }
]
const visualStyles = [
  { value: 'paper-cut', label: '纸片动画', caption: '温柔 · 有手作感' },
  { value: 'watercolor', label: '水彩手绘', caption: '轻柔 · 像画册' },
  { value: 'soft-cartoon', label: '柔软卡通', caption: '明快 · 有生命力' }
]
const selectedRange = ref('30d')
const selectedStyle = ref('paper-cut')
const studioMode = ref('film')
const videoDirection = ref('')
const diaryEntries = ref([])
const isLoadingDiaries = ref(false)
const diaryError = ref('')
const importedSources = ref([])
const fileInput = ref(null)
const isReadingFiles = ref(false)
const fileError = ref('')
const externalProcessingConfirmed = ref(false)
const sourceProcessingConfirmed = ref(false)
const sourceQuestion = ref('')
const activityCsv = ref(null)
const activityError = ref('')
const readingActivity = ref(false)
const reviewFrom = ref('')
const reviewTo = ref('')
const activitySample = `${import.meta.env.BASE_URL}activity-sample.csv`
const defaultActivityQuestion = '哪些运动日期有日记可以交叉核对？请区分两边都提到的活动、仅有 CSV 记录，以及仅有同日日记但内容不匹配的情况。'
watch([activityCsv, reviewFrom, reviewTo], () => { sourceProcessingConfirmed.value = false })
const submittingReview = ref(false)
const reviewError = ref('')
const videoStatus = ref(null)
const videoStatusError = ref('')
const isGeneratingVideo = ref(false)
const videoError = ref('')
const route = useRoute()
const router = useRouter()
const recentTasks = ref([])
const activeTask = computed(() => typeof route.query.task === 'string' ? route.query.task : '')

const todayLabel = new Intl.DateTimeFormat('zh-CN', {
  month: 'long', day: 'numeric', weekday: 'long'
}).format(new Date())
const rangeDescription = computed(() => memoryRanges.find(item => item.value === selectedRange.value)?.label || '近 30 天')
const rangeStart = computed(() => {
  const now = new Date()
  let from = null
  if (selectedRange.value === 'today') {
    from = new Date(now.getFullYear(), now.getMonth(), now.getDate())
  } else if (selectedRange.value === '7d') {
    from = new Date(now)
    from.setDate(from.getDate() - 6)
    from.setHours(0, 0, 0, 0)
  } else if (selectedRange.value === '30d') {
    from = new Date(now)
    from.setDate(from.getDate() - 29)
    from.setHours(0, 0, 0, 0)
  } else if (selectedRange.value === 'year') {
    from = new Date(now.getFullYear(), 0, 1)
  } else if (selectedRange.value === '6m') {
    from = new Date(now.getFullYear(), now.getMonth() - 6, now.getDate())
  }
  return from
})

const selectedEntries = computed(() => {
  const matching = diaryEntries.value
    .filter(entry => entry.createdAt && entry.content)
    .filter(entry => !rangeStart.value || new Date(entry.createdAt) >= rangeStart.value)
    .sort((left, right) => new Date(left.createdAt) - new Date(right.createdAt))
  return evenlySample(matching, 20)
})
const selectedMomentCount = computed(() => selectedEntries.value.length)
const canGenerateVideo = computed(() =>
  Boolean(videoStatus.value?.configured)
  && externalProcessingConfirmed.value
  && !isGeneratingVideo.value
  && (selectedEntries.value.length > 0 || importedSources.value.length > 0))
const canAnalyzeSources = computed(() =>
  Boolean(sourceQuestion.value.trim() || activityCsv.value)
  && sourceProcessingConfirmed.value
  && !readingActivity.value
  && !(reviewFrom.value && reviewTo.value && reviewFrom.value > reviewTo.value)
  && (activityCsv.value || diaryEntries.value.length > 0 || importedSources.value.length > 0))

const evenlySample = (items, limit) => {
  if (items.length <= limit) return items
  return Array.from({ length: limit }, (_, index) => items[Math.round(index * (items.length - 1) / (limit - 1))])
}

const localDate = value => {
  const date = new Date(value)
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

const refreshVideoStatus = async () => {
  videoStatusError.value = ''
  try {
    videoStatus.value = await getMemoryVideoStatus()
  } catch (error) {
    videoStatusError.value = '暂时无法读取视频服务状态，请检查后端是否已重启。'
    videoStatus.value = null
  }
}

const loadDiaries = async () => {
  isLoadingDiaries.value = true
  diaryError.value = ''
  try {
    diaryEntries.value = await listDiaries()
  } catch (error) {
    diaryError.value = error.response?.data?.message || '日记暂时无法加载。'
  } finally {
    isLoadingDiaries.value = false
  }
}

const readPdfText = async file => {
  const [{ GlobalWorkerOptions, getDocument }, { default: workerUrl }] = await Promise.all([
    import('pdfjs-dist'),
    import('pdfjs-dist/build/pdf.worker.min.mjs?url')
  ])
  GlobalWorkerOptions.workerSrc = workerUrl
  const loadingTask = getDocument({
    data: new Uint8Array(await file.arrayBuffer()),
    useSystemFonts: true
  })
  const pdf = await loadingTask.promise
  const maxPages = Math.min(pdf.numPages, 80)
  const pages = []
  for (let pageNumber = 1; pageNumber <= maxPages; pageNumber += 1) {
    const page = await pdf.getPage(pageNumber)
    const content = await page.getTextContent()
    pages.push(content.items.map(item => ('str' in item ? item.str : '')).filter(Boolean).join(' '))
    page.cleanup()
  }
  await pdf.destroy()
  if (pdf.numPages > maxPages) pages.push(`\n[只读取前 ${maxPages} 页]`)
  return pages.join('\n').trim()
}

const readSourceFile = async file => {
  if (file.size > 10 * 1024 * 1024) throw new Error('单份文件不能超过 10 MB。')
  const extension = file.name.split('.').pop()?.toLowerCase()
  let text = ''
  if (extension === 'pdf' || file.type === 'application/pdf') {
    text = await readPdfText(file)
  } else if (['txt', 'md', 'csv', 'json'].includes(extension)) {
    text = await file.text()
    if (extension === 'json') {
      try {
        text = JSON.stringify(JSON.parse(text), null, 2)
      } catch {
        throw new Error(`${file.name} 不是有效的 JSON 文件。`)
      }
    }
  } else {
    throw new Error(`${file.name} 的格式暂不支持。`)
  }
  if (!text.trim()) throw new Error(`${file.name} 没有可读取的文本；扫描版 PDF 需要先 OCR。`)
  return {
    name: file.name,
    kind: extension.toUpperCase(),
    text: text.slice(0, 12000)
  }
}

const handleFiles = async event => {
  const files = Array.from(event.target.files || [])
  event.target.value = ''
  if (!files.length) return
  fileError.value = ''
  isReadingFiles.value = true
  try {
    if (importedSources.value.length + files.length > 5) {
      throw new Error('最多同时加入 5 份资料。')
    }
    const loaded = []
    for (const file of files) loaded.push(await readSourceFile(file))
    const combinedLength = [...importedSources.value, ...loaded]
      .reduce((sum, source) => sum + source.text.length, 0)
    if (combinedLength > 12000) throw new Error('导入资料总文本不能超过 12,000 字，请减少文件或缩小报告范围。')
    importedSources.value.push(...loaded)
  } catch (error) {
    fileError.value = error.message || '读取资料失败。'
  } finally {
    isReadingFiles.value = false
  }
}

const removeSource = index => {
  importedSources.value.splice(index, 1)
  fileError.value = ''
}

const readActivityCsv = async event => {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  activityError.value = ''
  readingActivity.value = true
  try {
    if (!file.name.toLowerCase().endsWith('.csv')) throw new Error('请选择 CSV 文件。')
    if (file.size > 256 * 1024) throw new Error('运动 CSV 太大，请缩小导出范围。')
    const text = await file.text()
    if (!text.trim() || text.length > 65536) {
      throw new Error('运动 CSV 必须包含内容，且最多 65,536 字符。')
    }
    activityCsv.value = { name: file.name, text }
  } catch (error) {
    activityError.value = error.message || '无法读取运动 CSV。'
  } finally {
    readingActivity.value = false
  }
}

const removeActivityCsv = () => {
  activityCsv.value = null
  activityError.value = ''
}

const openTask = async id => {
  const task = recentTasks.value.find(item => String(item.id) === String(id))
  if (task) studioMode.value = task.kind === 'MEMORY_VIDEO' ? 'film' : 'sources'
  await router.replace({ query: { task: id } })
  await nextTick()
  document.querySelector('[aria-label="最近任务"]')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

const submit = async input => {
  const task = await createTask({
    sources: importedSources.value.map(({ name, text }) => ({ name, text })),
    ...input
  })
  recentTasks.value = [task, ...recentTasks.value].slice(0, 25)
  await openTask(task.id)
}

const createMemoryVideo = async () => {
  if (!canGenerateVideo.value) return
  videoError.value = ''
  isGeneratingVideo.value = true
  try {
    await submit({
      kind: 'MEMORY_VIDEO',
      from: rangeStart.value ? localDate(rangeStart.value) : null,
      externalProcessingConfirmed: externalProcessingConfirmed.value,
      style: selectedStyle.value,
      question: videoDirection.value.trim(),
      diaryIds: selectedEntries.value.map(entry => entry.id)
    })
  } catch (error) {
    videoError.value = error.response?.data?.message || error.message || '短片生成失败，请稍后重试。'
  } finally {
    isGeneratingVideo.value = false
  }
}

const analyzeSources = () => {
  if (!canAnalyzeSources.value) return
  continueSourceAnalysis({ question: sourceQuestion.value.trim() || defaultActivityQuestion })
}

const continueSourceAnalysis = async ({ question, previousTaskId }) => {
  if (!question || submittingReview.value || !sourceProcessingConfirmed.value) return
  submittingReview.value = true
  reviewError.value = ''
  try {
    await submit({
      kind: 'PERSONAL_REVIEW', question, previousTaskId, externalProcessingConfirmed: true,
      from: reviewFrom.value || null, to: reviewTo.value || null, activityCsv: activityCsv.value
    })
  } catch (error) {
    reviewError.value = error.response?.data?.message || '暂时无法提交回顾任务。'
  } finally {
    submittingReview.value = false
  }
}

onMounted(() => {
  loadDiaries()
  refreshVideoStatus()
  listTasks().then(tasks => {
    recentTasks.value = tasks
    const task = tasks.find(item => String(item.id) === String(activeTask.value))
    if (task) studioMode.value = task.kind === 'MEMORY_VIDEO' ? 'film' : 'sources'
  }).catch(() => {})
})
</script>

<style scoped src="./SuperAgent.css"></style>
