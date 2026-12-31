<template>
  <main class="page-shell studio-page page-enter">
    <header class="page-topbar">
      <RouterLink class="brand-lockup" to="/">
        <BrandMascot />
        <div>
          <div class="brand-name">RelaMind</div>
          <div class="brand-caption">让生活记录有新的回响</div>
        </div>
      </RouterLink>
      <span class="page-date">{{ todayLabel }}</span>
    </header>

    <section class="studio-hero">
      <div class="studio-hero-copy">
        <span class="eyebrow">回忆创作</span>
        <h1 class="display-title">把走过的日子，<br /><em>做成可以回看的故事。</em></h1>
        <p>从一页日记、一段时间，或一份生活报告开始。<br />素材由你挑选，RelaMind 帮你整理线索与表达。</p>
      </div>
      <div class="studio-art" aria-hidden="true">
        <div class="art-sun"></div>
        <div class="art-hill hill-back"></div>
        <div class="art-hill hill-front"></div>
        <div class="art-frame"><span>镜头</span><strong>01</strong></div>
        <span class="art-spark spark-a">✳</span>
        <span class="art-spark spark-b">✦</span>
      </div>
    </section>

    <nav class="studio-shortcuts" aria-label="创作方式">
      <a href="#memory-film" class="shortcut-card">
        <span class="shortcut-icon film-icon" aria-hidden="true">▣</span>
        <span><strong>创作回忆短片</strong><small>从日记与生活资料里选取片段</small></span>
        <span class="shortcut-arrow" aria-hidden="true">↘</span>
      </a>
      <a href="#source-import" class="shortcut-card">
        <span class="shortcut-icon source-icon" aria-hidden="true">⌁</span>
        <span><strong>导入年度报告</strong><small>把健康、音乐、消费等记录放在一起</small></span>
        <span class="shortcut-arrow" aria-hidden="true">↘</span>
      </a>
    </nav>

    <section v-if="recentTasks.length || activeTask" class="studio-panel surface-card" aria-label="最近任务">
      <h2>最近任务</h2>
      <div class="range-options">
        <button v-for="(task, index) in recentTasks" :key="task.id" type="button"
                :class="{ selected: activeTask === task.id }" @click="openTask(task.id)">
          {{ task.kind === 'MEMORY_VIDEO' ? '短片' : '回顾' }} {{ recentTasks.length - index }}
        </button>
      </div>
      <TaskProgress v-if="activeTask" :key="activeTask" :id="activeTask"
                    :allow-followup="sourceProcessingConfirmed" @followup="continueSourceAnalysis" />
    </section>

    <section id="memory-film" class="studio-panel surface-card">
      <div class="panel-heading">
        <div>
          <span class="eyebrow">01 · 回忆短片</span>
          <h2 class="display-title">做一段关于自己的小电影</h2>
          <p>选一个时间范围和画面气质。你可以从今天开始，也可以回望更长的一段人生。</p>
        </div>
        <span class="panel-emblem" aria-hidden="true">✳</span>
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

    <section id="source-import" class="studio-panel source-panel surface-card">
      <div class="panel-heading">
        <div>
          <span class="eyebrow">02 · PERSONAL SOURCES</span>
          <h2 class="display-title">把生活的其他片段也带进来</h2>
          <p>添加你从其他应用导出的年度报告或账单，再和日记一起回顾。</p>
        </div>
        <span class="panel-emblem source-emblem" aria-hidden="true">⌁</span>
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
import BrandMascot from '../components/BrandMascot.vue'
import BottomNavigation from '../components/BottomNavigation.vue'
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
  listTasks().then(tasks => { recentTasks.value = tasks }).catch(() => {})
})
</script>

<style scoped>
.studio-page {
  max-width: 1120px;
}

.studio-hero {
  min-height: 255px;
  position: relative;
  display: flex;
  align-items: center;
  overflow: hidden;
  padding: 28px 40px;
  border: 1px solid rgba(99, 111, 87, 0.1);
  border-radius: 31px;
  background:
    radial-gradient(circle at 81% 45%, rgba(223, 224, 208, 0.76), transparent 15rem),
    linear-gradient(126deg, rgba(255, 254, 250, 0.95), rgba(239, 235, 224, 0.92));
  box-shadow: var(--shadow-soft);
}

.studio-hero-copy {
  position: relative;
  z-index: 2;
}

.studio-hero h1 {
  margin: 14px 0 9px;
  font-size: clamp(34px, 4.5vw, 51px);
  line-height: 1.18;
}

.studio-hero h1 em {
  color: var(--moss);
  font-style: normal;
}

.studio-hero p,
.panel-heading p {
  margin: 0;
  color: var(--ink-soft);
  font-size: 12px;
  line-height: 1.8;
}

.studio-art {
  width: 325px;
  height: 225px;
  position: absolute;
  right: 24px;
  bottom: 0;
  overflow: hidden;
}

.art-sun {
  width: 93px;
  height: 93px;
  position: absolute;
  top: 23px;
  right: 78px;
  border-radius: 50%;
  background: #e8d2ae;
  box-shadow: 0 0 0 15px rgba(232, 210, 174, 0.2);
}

.art-hill {
  position: absolute;
  right: -5%;
  bottom: -31%;
  width: 112%;
  height: 74%;
  border-radius: 50% 50% 0 0;
}

.hill-back {
  right: 16%;
  bottom: -15%;
  width: 97%;
  background: #a8b099;
  transform: rotate(-13deg);
}

.hill-front {
  bottom: -40%;
  background: #687d61;
  transform: rotate(8deg);
}

.art-frame {
  width: 139px;
  height: 106px;
  position: absolute;
  top: 61px;
  left: 38px;
  z-index: 2;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  padding: 11px 13px;
  transform: rotate(-8deg);
  border: 6px solid #fffdf5;
  background: rgba(255, 253, 245, 0.15);
  box-shadow: 0 8px 21px rgba(48, 53, 47, 0.14);
}

.art-frame span {
  color: rgba(255, 253, 245, 0.83);
  font-size: 8px;
  letter-spacing: 0.15em;
}

.art-frame strong {
  color: #fffdf5;
  font-family: 'Playfair Display', Georgia, serif;
  font-size: 33px;
  font-weight: 500;
}

.art-spark {
  position: absolute;
  z-index: 3;
  color: #fff6dc;
}

.spark-a { top: 26px; right: 30px; font-size: 25px; }
.spark-b { top: 57px; left: 10px; color: var(--clay); font-size: 14px; }

.studio-shortcuts {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  margin: 14px 0;
}

.shortcut-card {
  min-height: 78px;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 13px 17px;
  border: 1px solid rgba(92, 102, 82, 0.12);
  border-radius: 19px;
  background: rgba(255, 254, 250, 0.73);
  transition: transform 170ms ease, border-color 170ms ease, box-shadow 170ms ease;
}

.shortcut-card:hover {
  transform: translateY(-2px);
  border-color: rgba(71, 96, 68, 0.23);
  box-shadow: var(--shadow-card);
}

.shortcut-icon {
  width: 39px;
  height: 39px;
  flex: 0 0 39px;
  display: grid;
  place-items: center;
  border-radius: 14px;
  color: #64775b;
  background: var(--moss-soft);
  font-size: 20px;
}

.source-icon {
  color: #9a6b55;
  background: var(--clay-soft);
}

.shortcut-card > span:nth-child(2) {
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.shortcut-card strong { font-size: 12px; }
.shortcut-card small { color: var(--ink-faint); font-size: 10px; }
.shortcut-arrow { margin-left: auto; color: var(--moss); font-size: 20px; }

.studio-panel {
  margin-top: 14px;
  padding: 24px;
  scroll-margin-top: 18px;
}

.panel-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 20px;
}

.panel-heading h2 {
  margin: 8px 0 6px;
  font-size: 25px;
}

.panel-emblem {
  width: 49px;
  height: 49px;
  flex: 0 0 49px;
  display: grid;
  place-items: center;
  border-radius: 17px 17px 17px 5px;
  color: #9b6b51;
  background: #f2e5d9;
  font-size: 26px;
}

.source-emblem {
  color: #64775b;
  background: var(--moss-soft);
}

.creator-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.08fr) minmax(270px, 0.92fr);
  align-items: start;
  gap: 21px;
}

.creator-controls { min-width: 0; }

.control-group {
  min-width: 0;
  padding: 0;
  margin: 0 0 17px;
  border: 0;
}

.control-group legend,
.direction-label {
  display: block;
  margin-bottom: 8px;
  color: #555d50;
  font-size: 11px;
  font-weight: 700;
}

.range-options {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.range-options button {
  min-height: 33px;
  padding: 0 12px;
  border: 1px solid rgba(92, 102, 82, 0.12);
  border-radius: 999px;
  color: #7d8377;
  background: #f8f6f0;
  font-size: 10px;
  cursor: pointer;
  transition: background 150ms ease, color 150ms ease, border-color 150ms ease;
}

.range-options button.selected {
  border-color: transparent;
  color: white;
  background: var(--moss);
}

.style-options {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 6px;
}

.style-option {
  min-width: 0;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
  padding: 8px;
  border: 1px solid transparent;
  border-radius: 14px;
  background: #f7f5ef;
  text-align: left;
  cursor: pointer;
}

.style-option.selected {
  border-color: rgba(101, 125, 93, 0.42);
  background: #f1f3eb;
}

.style-preview {
  width: 100%;
  height: 43px;
  position: relative;
  overflow: hidden;
  border-radius: 9px;
  background: #dfe2d3;
}

.style-preview::before,
.style-preview::after,
.style-preview i,
.style-preview b {
  position: absolute;
  display: block;
  content: '';
}

.style-preview::before {
  width: 23px;
  height: 23px;
  top: 6px;
  right: 13px;
  border-radius: 50%;
  background: #e7c99d;
}

.style-preview::after {
  width: 90%;
  height: 34px;
  left: -8px;
  bottom: -18px;
  border-radius: 50%;
  background: #829074;
  transform: rotate(-7deg);
}

.style-preview i {
  width: 85%;
  height: 29px;
  right: -8px;
  bottom: -18px;
  border-radius: 50%;
  background: #597150;
}

.style-preview b {
  z-index: 1;
  width: 10px;
  height: 13px;
  left: 25px;
  bottom: 6px;
  border-radius: 8px 8px 5px 5px;
  background: #e7e2cd;
}

.style-watercolor .style-preview { background: #e6d9d4; filter: saturate(0.78); }
.style-watercolor .style-preview::after { background: #a9a6ae; }
.style-watercolor .style-preview i { background: #807f91; }
.style-soft-cartoon .style-preview { background: #d8e3d4; }
.style-soft-cartoon .style-preview::after { background: #e3b78f; }
.style-soft-cartoon .style-preview i { background: #7d9870; }

.style-option > span:last-child {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.style-option strong { font-size: 10px; }
.style-option small { color: #96998f; font-size: 8px; }

.direction-label span {
  margin-left: 5px;
  color: #a0a398;
  font-weight: 400;
}

.direction-label + textarea,
.source-analysis textarea {
  width: 100%;
  min-height: 65px;
  padding: 10px 12px;
  resize: vertical;
  border: 1px solid rgba(92, 102, 82, 0.15);
  border-radius: 13px;
  outline: 0;
  color: var(--ink);
  background: #fffefa;
  font-size: 11px;
  line-height: 1.65;
}

.direction-label + textarea::placeholder,
.source-analysis textarea::placeholder { color: #a6a99f; }

.direction-label + textarea:focus,
.source-analysis textarea:focus {
  border-color: rgba(101, 125, 93, 0.42);
  box-shadow: 0 0 0 4px rgba(101, 125, 93, 0.08);
}

.material-summary {
  display: flex;
  align-items: center;
  gap: 9px;
  margin-top: 12px;
  padding: 10px;
  border-radius: 14px;
  background: #f3f2eb;
}

.material-symbol {
  width: 31px;
  height: 31px;
  flex: 0 0 31px;
  display: grid;
  place-items: center;
  border-radius: 11px;
  color: var(--moss-dark);
  background: var(--moss-soft);
}

.material-summary div:nth-child(2) {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 3px;
}

.material-summary strong { font-size: 10px; }
.material-summary span { color: #92968b; font-size: 9px; line-height: 1.4; }
.text-button { padding: 4px; border: 0; color: var(--moss-dark); background: transparent; font-size: 10px; cursor: pointer; }
.text-button:disabled { opacity: 0.5; cursor: not-allowed; }

.consent-row {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  margin-top: 12px;
  color: #858a7e;
  font-size: 9px;
  line-height: 1.6;
  cursor: pointer;
}

.consent-row input {
  width: 15px;
  height: 15px;
  flex: 0 0 15px;
  margin: 1px 0 0;
  accent-color: var(--moss);
}

.video-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 11px;
  margin-top: 13px;
}

.video-actions .primary-button {
  min-height: 42px;
  padding: 0 16px;
  font-size: 11px;
}

.provider-status {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #a16e58;
  font-size: 9px;
}

.provider-status i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #c7795e;
}

.provider-status.ready { color: var(--moss-dark); }
.provider-status.ready i { background: #6b9a5a; }

.provider-help,
.import-footnote {
  margin: 8px 0 0;
  color: #999d93;
  font-size: 9px;
  line-height: 1.6;
}

.provider-help code {
  padding: 1px 4px;
  border-radius: 4px;
  color: #6a7164;
  background: #eeece5;
  font-size: 9px;
}

.inline-error { margin: 7px 0 0; color: #a44f45; font-size: 10px; line-height: 1.5; }

.film-preview {
  min-height: 360px;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  border: 1px solid rgba(88, 100, 75, 0.14);
  border-radius: 20px;
  background: #f0eee6;
}

.film-preview > video {
  width: 100%;
  aspect-ratio: 9 / 14;
  max-height: 420px;
  display: block;
  object-fit: contain;
  background: #252a25;
}

.preview-placeholder {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 22px 18px;
  text-align: center;
}

.preview-window {
  width: min(190px, 76%);
  aspect-ratio: 9 / 12;
  position: relative;
  overflow: hidden;
  margin-bottom: 17px;
  border: 7px solid #fffdf7;
  border-radius: 13px;
  background: #dfe1d4;
  box-shadow: 0 14px 30px rgba(48, 53, 47, 0.13);
}

.preview-landscape {
  position: absolute;
  inset: 0;
  overflow: hidden;
  background: linear-gradient(#d9ded4 0%, #ebe3d4 56%, #d7d9ca 100%);
}

.preview-moon {
  width: 41px;
  height: 41px;
  position: absolute;
  top: 18%;
  right: 17%;
  border-radius: 50%;
  background: #e7c99e;
  box-shadow: 0 0 0 9px rgba(231, 201, 158, 0.2);
}

.preview-hill {
  position: absolute;
  bottom: -22%;
  width: 120%;
  height: 67%;
  border-radius: 50% 50% 0 0;
}

.hill-a { left: -38%; background: #9daa92; transform: rotate(10deg); }
.hill-b { right: -43%; bottom: -36%; background: #6f8268; transform: rotate(-13deg); }

.preview-play {
  position: absolute;
  top: 50%;
  left: 50%;
  z-index: 2;
  width: 43px;
  height: 43px;
  display: grid;
  place-items: center;
  padding-left: 3px;
  border: 1px solid rgba(255, 255, 255, 0.65);
  border-radius: 50%;
  color: white;
  background: rgba(48, 53, 47, 0.28);
  transform: translate(-50%, -50%);
  font-size: 13px;
}

.preview-label {
  position: absolute;
  right: 7px;
  bottom: 8px;
  left: 7px;
  z-index: 3;
  color: rgba(255, 253, 247, 0.86);
  font-size: 7px;
  letter-spacing: 0.14em;
}

.preview-placeholder > strong { font-family: 'Playfair Display', 'Songti SC', serif; font-size: 15px; font-weight: 500; }
.preview-placeholder > span { margin-top: 5px; color: #90958a; font-size: 9px; line-height: 1.5; }

.storyboard-card {
  padding: 13px 15px;
  border-top: 1px solid rgba(88, 100, 75, 0.12);
  background: rgba(255, 254, 250, 0.75);
}

.storyboard-card strong { color: #596251; font-size: 10px; }
.storyboard-card p { margin: 5px 0 0; color: #84897e; font-size: 9px; line-height: 1.6; white-space: pre-line; }
.download-video { display: inline-flex; gap: 5px; margin-top: 9px; color: var(--moss-dark); font-size: 10px; font-weight: 700; }

.import-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 0.92fr);
  align-items: start;
  gap: 18px;
}

.file-input { display: none; }

.dropzone {
  width: 100%;
  min-height: 137px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 5px;
  border: 1px dashed rgba(101, 125, 93, 0.38);
  border-radius: 18px;
  color: #596251;
  background: #f5f5ee;
  cursor: pointer;
  transition: border-color 160ms ease, background 160ms ease;
}

.dropzone:hover:not(:disabled) { border-color: var(--moss); background: #f0f2e9; }
.dropzone:disabled { opacity: 0.6; cursor: wait; }
.upload-mark { width: 31px; height: 31px; display: grid; place-items: center; margin-bottom: 3px; border-radius: 11px; color: var(--moss-dark); background: var(--moss-soft); font-size: 21px; }
.dropzone strong { font-size: 11px; }
.dropzone > span:not(.upload-mark) { color: #8f9488; font-size: 9px; }
.dropzone small { color: #a2a69b; font-size: 8px; }

.imported-list { display: grid; gap: 6px; margin-top: 9px; }

.imported-card {
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 9px;
  padding: 9px 10px;
  border: 1px solid rgba(92, 102, 82, 0.11);
  border-radius: 13px;
  background: #fffefa;
}

.document-icon {
  width: 29px;
  height: 29px;
  flex: 0 0 29px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  color: #9b6b51;
  background: var(--clay-soft);
  font-size: 14px;
}

.imported-info { min-width: 0; display: flex; flex: 1; flex-direction: column; gap: 2px; }
.imported-info strong { overflow: hidden; font-size: 9px; text-overflow: ellipsis; white-space: nowrap; }
.imported-info span { color: #969a90; font-size: 8px; }
.remove-source { width: 25px; height: 25px; border: 0; border-radius: 8px; color: #9c7566; background: transparent; font-size: 19px; cursor: pointer; }
.remove-source:hover { background: #f5eae5; }

.import-footnote { margin-top: 9px; }

.source-analysis {
  padding: 14px;
  border: 1px solid rgba(92, 102, 82, 0.11);
  border-radius: 18px;
  background: #f7f5ef;
}

.source-analysis .direction-label { line-height: 1.55; }
.activity-import { margin-top: 14px; }
.activity-file, .activity-selection { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.activity-picker { position: relative; padding: .5rem .75rem; cursor: pointer; }
.activity-picker input { position: absolute; inset: 0; width: 100%; cursor: pointer; opacity: 0; }
.activity-picker:focus-within { outline: 2px solid var(--moss); outline-offset: 2px; }
.activity-selection { margin: 8px 0 0; font-size: .8rem; overflow-wrap: anywhere; }
.review-dates { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: .5rem; }
.review-dates label { display: grid; gap: .35rem; font-size: .75rem; color: var(--ink-soft); }
.review-dates input {
  width: 100%; min-width: 0; box-sizing: border-box; border: 1px solid var(--glass-border); border-radius: 8px;
  padding: .4rem; color: var(--ink); background: rgba(12, 16, 30, .94); color-scheme: dark;
}
@media (max-width: 390px) { .review-dates { grid-template-columns: 1fr; } }
.source-analysis textarea { min-height: 82px; }
.source-consent { margin-top: 10px; }
.analyze-button { min-height: 39px; margin-top: 11px; font-size: 10px; }

.analysis-result {
  margin-top: 16px;
  padding-top: 15px;
  border-top: 1px solid var(--line);
}

.result-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.source-chat { min-height: 240px; max-height: 480px; margin-top: 8px; }

@media (max-width: 760px) {
  .studio-page { padding-right: 18px; padding-left: 18px; }
  .studio-hero { min-height: 232px; padding: 24px 23px; }
  .studio-hero h1 { font-size: clamp(31px, 7vw, 43px); }
  .studio-art { right: -60px; opacity: 0.68; transform: scale(0.78); transform-origin: right bottom; }
  .studio-hero-copy { max-width: 76%; }
  .creator-grid,
  .import-layout { grid-template-columns: 1fr; }
  .film-preview { min-height: 260px; }
  .preview-window { width: 130px; }
  .studio-panel { padding: 19px 17px; }
}

@media (max-width: 480px) {
  .studio-hero { min-height: 226px; padding: 23px 18px; border-radius: 25px; }
  .studio-hero-copy { max-width: 100%; }
  .studio-hero h1 { font-size: 32px; }
  .studio-hero p { max-width: 260px; font-size: 10px; }
  .studio-art { right: -117px; bottom: -29px; opacity: 0.37; transform: scale(0.72); }
  .studio-shortcuts { grid-template-columns: 1fr; gap: 7px; }
  .shortcut-card { min-height: 65px; padding: 10px 12px; }
  .shortcut-icon { width: 34px; height: 34px; flex-basis: 34px; }
  .shortcut-card small { font-size: 9px; }
  .studio-panel { padding: 17px 13px; }
  .panel-heading { margin-bottom: 15px; }
  .panel-heading h2 { font-size: 21px; }
  .panel-heading p { font-size: 10px; }
  .panel-emblem { width: 39px; height: 39px; flex-basis: 39px; font-size: 20px; }
  .style-option { padding: 6px; }
  .style-option strong { font-size: 9px; }
  .style-option small { font-size: 7px; }
  .video-actions { align-items: flex-start; flex-direction: column; gap: 8px; }
  .source-analysis { padding: 11px; }
}

.studio-hero {
  border-color: rgba(171, 158, 255, 0.15);
  background:
    radial-gradient(circle at 81% 45%, rgba(101, 86, 185, 0.19), transparent 15rem),
    linear-gradient(126deg, rgba(21, 26, 47, 0.98), rgba(13, 17, 32, 0.96));
}

.studio-hero h1 em { color: #8fe6d4; }
.studio-hero p { color: var(--ink-soft); }
.hill-back { background: #8278b9; }
.hill-front { background: #3c958d; }
.art-frame { border-color: #e8e0ff; background: rgba(28, 33, 59, 0.36); }
.art-spark { color: #d9d1ff; }
.spark-b { color: #ffb59e; }

.shortcut-card {
  border-color: rgba(177, 184, 255, 0.13);
  background: rgba(20, 25, 44, 0.84);
}

.shortcut-card:hover {
  border-color: rgba(117, 223, 198, 0.32);
  background: rgba(28, 34, 57, 0.96);
}

.shortcut-icon {
  color: #a9cfff;
  background: rgba(110, 137, 239, 0.16);
}

.source-icon {
  color: #ffb59e;
  background: rgba(243, 154, 128, 0.15);
}

.shortcut-card small,
.style-option small,
.material-summary span,
.consent-row,
.provider-help,
.import-footnote,
.provider-help code,
.preview-placeholder > span,
.storyboard-card p,
.dropzone > span:not(.upload-mark),
.dropzone small,
.imported-info span {
  color: var(--ink-faint);
}

.shortcut-arrow,
.text-button,
.download-video { color: var(--moss); }

.studio-panel {
  border-color: var(--glass-border);
  background: var(--glass-fill);
}

.panel-emblem {
  color: #ffd1b7;
  background: rgba(243, 154, 128, 0.15);
}

.source-emblem {
  color: #a9f0dc;
  background: rgba(91, 210, 190, 0.15);
}

.control-group legend,
.direction-label { color: var(--ink-soft); }

.range-options button {
  border-color: rgba(177, 184, 255, 0.13);
  color: var(--ink-faint);
  background: rgba(27, 32, 53, 0.92);
}

.range-options button.selected {
  color: #081a1b;
  background: var(--moss);
}

.style-option {
  border-color: rgba(177, 184, 255, 0.1);
  color: var(--ink);
  background: rgba(27, 32, 53, 0.9);
}

.style-option.selected {
  border-color: rgba(117, 223, 198, 0.42);
  background: rgba(65, 113, 108, 0.2);
}

.direction-label span { color: var(--ink-faint); }

.direction-label + textarea,
.source-analysis textarea {
  border-color: rgba(177, 184, 255, 0.17);
  color: var(--ink);
  background: rgba(12, 16, 30, 0.94);
}

.direction-label + textarea::placeholder,
.source-analysis textarea::placeholder { color: #858ba5; }

.direction-label + textarea:focus,
.source-analysis textarea:focus {
  border-color: rgba(117, 223, 198, 0.42);
  box-shadow: 0 0 0 4px rgba(117, 223, 198, 0.08);
}

.material-summary,
.source-analysis {
  border-color: rgba(177, 184, 255, 0.12);
  background: rgba(26, 31, 51, 0.88);
}

.material-symbol,
.upload-mark {
  color: #a9f0dc;
  background: rgba(91, 210, 190, 0.15);
}

.provider-status { color: #ffb49d; }
.provider-status i { background: #f39a80; }
.provider-status.ready { color: var(--moss); }
.provider-status.ready i { background: var(--moss); }

.provider-help code {
  color: #d0d4ed;
  background: rgba(177, 184, 255, 0.12);
}

.inline-error { color: #ffaaa1; }

.film-preview {
  border-color: rgba(177, 184, 255, 0.15);
  background: rgba(12, 16, 30, 0.85);
}

.film-preview > video { background: #060811; }
.preview-window { border-color: rgba(230, 226, 255, 0.86); }

.storyboard-card {
  border-top-color: rgba(177, 184, 255, 0.13);
  background: rgba(22, 27, 46, 0.93);
}

.storyboard-card strong { color: var(--ink-soft); }

.dropzone {
  border-color: rgba(117, 223, 198, 0.38);
  color: var(--ink);
  background: rgba(18, 25, 40, 0.93);
}

.dropzone:hover:not(:disabled) {
  border-color: var(--moss);
  background: rgba(34, 49, 57, 0.92);
}

.imported-card {
  border-color: rgba(177, 184, 255, 0.12);
  background: rgba(16, 21, 38, 0.94);
}

.document-icon {
  color: #ffc7ad;
  background: rgba(243, 154, 128, 0.16);
}

.remove-source { color: #ffb29e; }
.remove-source:hover { background: rgba(243, 154, 128, 0.14); }

.source-analysis textarea { background: rgba(12, 16, 30, 0.94); }
</style>
