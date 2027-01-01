<template>
  <div class="diary-container">
    <header class="header">
      <div class="diary-heading">
        <span class="page-section-name">日记</span>
      </div>
      <div class="date-display">{{ currentDate }}</div>
    </header>
    
    <main class="main-content-wrapper">
      <section class="diary-form">
        <div v-if="editingDiaryId" class="editing-note">
          正在修改 {{ editingDate }} 的日记
          <button type="button" @click="cancelEdit">取消修改</button>
        </div>
        <div class="form-intro">
          <span class="section-kicker">今天</span>
          <h2>记下这一刻</h2>
        </div>
        <!-- 心情选择 -->
        <fieldset class="form-section mood-section">
          <legend class="form-label">此刻的心情 <span>可选</span></legend>
          <div class="mood-selector" role="group" aria-label="选择此刻的心情">
            <button
              type="button"
              v-for="mood in moods" 
              :key="mood.value"
              class="mood-item"
              :class="[`mood-${mood.value}`, { active: selectedMood === mood.value }]"
              :aria-pressed="selectedMood === mood.value"
              :aria-label="`心情：${mood.label}`"
              @click="toggleMood(mood.value)"
            >
              <span class="mood-orb" aria-hidden="true"><span class="mood-emoji">{{ mood.emoji }}</span></span>
              <span class="mood-text">{{ mood.label }}</span>
            </button>
          </div>
          <p class="mood-hint" aria-live="polite">
            <span class="hint-sparkle" aria-hidden="true">✦</span>
            {{ selectedMood ? `已选择「${moodLabel(selectedMood)}」` : '还没有确定的答案？也可以先跳过。' }}
          </p>
        </fieldset>

        <!-- 标签选择 -->
        <div class="form-section">
          <label class="form-label" for="diary-tag-input">给这段经历一个主题 <span>可选</span></label>
          <div class="tags-input">
            <div class="tag-list">
              <span 
                v-for="(tag, index) in selectedTags" 
                :key="index"
                class="tag-item"
              >
                {{ tag }}
                <button type="button" class="tag-remove" :aria-label="`移除标签 ${tag}`" @click="removeTag(index)">×</button>
              </span>
            </div>
            <input 
              id="diary-tag-input"
              v-model="tagInput"
              type="text"
              class="tag-input"
              placeholder="输入标签后按回车添加"
              @keyup.enter="addTag"
            />
          </div>
          <div class="common-tags">
            <button
              type="button"
              v-for="tag in commonTags" 
              :key="tag"
              class="common-tag"
              @click="addCommonTag(tag)"
            >
              {{ tag }}
            </button>
          </div>
        </div>

        <!-- 日记内容 -->
        <div class="form-section writing-section">
          <label class="form-label" for="diary-content">写下此刻 <span>只属于你的空间</span></label>
          <textarea
            id="diary-content"
            v-model="diaryContent"
            class="diary-textarea"
            placeholder="今天有什么时刻留在了你心里？&#10;&#10;可以写一件小事、一种感觉，或一个还没有答案的问题……"
            rows="12"
          ></textarea>
          <div class="writing-meta">
            <span class="writing-prompt"><span aria-hidden="true">☾</span> 慢一点，听听自己真正想说什么</span>
            <span class="char-count">{{ diaryContent.length }} 字</span>
          </div>
        </div>

        <!-- 操作按钮 -->
        <div class="form-actions">
          <button 
            class="btn btn-secondary" 
            @click="clearForm"
            :disabled="isSaving"
          >
            清空
          </button>
          <button 
            class="btn btn-primary" 
            @click="saveDiary"
            :disabled="isSaving || !diaryContent.trim()"
          >
            <span v-if="isSaving">保存中...</span>
            <span v-else>{{ editingDiaryId ? '保存修改' : '保存日记' }}</span>
          </button>
        </div>

        <!-- 保存提示 -->
        <div v-if="saveMessage" :class="['save-message', saveSuccess ? 'success' : 'error']">
          {{ saveMessage }}
        </div>
      </section>

      <section class="diary-panel">
        <div class="panel-heading">
          <div>
            <h2>日记回顾</h2>
            <p>用一段时间里的原始记录生成观察，并查看每条观察对应的证据。</p>
          </div>
          <div class="range-selector" aria-label="回顾时间范围">
            <button
              v-for="days in reviewRanges"
              :key="days"
              type="button"
              :class="{ active: reviewDays === days }"
              @click="reviewDays = days"
            >{{ days }} 天</button>
          </div>
        </div>
        <label class="form-label" for="review-question">想重点回顾什么？（可选）</label>
        <textarea
          id="review-question"
          v-model="reviewQuestion"
          class="review-question"
          maxlength="500"
          placeholder="例如：最近哪些事情让我更有能量？"
          rows="2"
        ></textarea>
        <div class="review-actions">
          <span class="helper-copy">最多分析最近 20 篇；统计包含范围内全部日记。</span>
          <button class="btn btn-primary" :disabled="isReviewing" @click="runReview">
            {{ isReviewing ? '正在回顾…' : '✨ 生成回顾' }}
          </button>
        </div>
        <p v-if="reviewError" class="review-error">{{ reviewError }}</p>
        <div v-if="review" class="review-result">
          <div class="review-summary">
            <strong>{{ review.from }} 至 {{ review.through }}</strong>
            <span>共 {{ review.totalEntries }} 篇，AI 分析 {{ review.analyzedEntries }} 篇</span>
          </div>
          <p v-if="review.analysisStatus === 'no_entries'" class="empty-state">
            这个时间范围还没有日记。记录几次之后，就可以在这里回顾自己的经历。
          </p>
          <p v-else-if="review.analysisStatus === 'reflection_unavailable'" class="helper-copy">
            统计和原始证据已加载，但 AI 回顾暂时不可用；稍后可以重试。
          </p>
          <div v-if="Object.keys(review.moodCounts || {}).length" class="mood-summary">
            <span v-for="(count, mood) in review.moodCounts" :key="mood" class="review-chip">
              {{ moodLabel(mood) }}：{{ count }}
            </span>
            <small>心情统计来自你保存时选择的标签，不是 AI 判断。</small>
          </div>
          <div v-if="review.insights?.length" class="insight-list">
            <article v-for="(insight, index) in review.insights" :key="index" class="insight-card">
              <p>{{ insight.observation }}</p>
              <div class="source-list">
                <span>相关记录：</span>
                <a
                  v-for="evidenceId in insight.evidenceIds"
                  :key="evidenceId"
                  :href="`#evidence-${evidenceId}`"
                >{{ evidenceDate(evidenceId) }}</a>
              </div>
            </article>
          </div>
          <details v-if="review.evidence?.length" class="evidence-list">
            <summary>查看本次分析使用的 {{ review.evidence.length }} 篇日记证据</summary>
            <article
              v-for="item in review.evidence"
              :id="`evidence-${item.id}`"
              :key="item.id"
              class="evidence-card"
            >
              <div class="evidence-meta">
                <strong>{{ item.date }} · {{ moodLabel(item.mood) }}</strong>
                <span v-if="item.tags?.length">{{ item.tags.join(' · ') }}</span>
              </div>
              <p>{{ item.excerpt }}</p>
            </article>
          </details>
          <p class="review-disclaimer">
            这些观察是对文字的辅助整理，不是诊断或确定结论。请通过原始日记核对它们。
          </p>
        </div>
      </section>

      <section class="diary-panel history-panel">
        <div class="panel-heading">
          <div>
            <h2>我的日记</h2>
            <p>日记保存在个人数据库中；AI 检索索引是可重建的辅助数据。</p>
          </div>
          <button class="btn btn-secondary" :disabled="isLoadingDiaries" @click="loadDiaries">
            {{ isLoadingDiaries ? '加载中…' : '刷新' }}
          </button>
        </div>
        <p v-if="diaryLoadError" class="review-error">{{ diaryLoadError }}</p>
        <p v-else-if="!diaries.length" class="empty-state">还没有保存的日记。</p>
        <article v-for="entry in diaries" :id="`entry-${entry.id}`" :key="entry.id" class="history-entry"
                 :class="{ 'referenced-entry': route.query.entry === entry.id }">
          <div class="history-entry-heading">
            <strong>{{ formatDiaryDate(entry.createdAt) }}</strong>
            <span>{{ moodLabel(entry.mood) }}</span>
            <button type="button" class="edit-entry" @click="startEdit(entry)">编辑</button>
            <button type="button" class="delete-entry" @click="removeDiary(entry)">删除</button>
          </div>
          <div v-if="entry.tags?.length" class="history-tags">{{ entry.tags.join(' · ') }}</div>
          <details :open="route.query.entry === entry.id">
            <summary>查看日记内容</summary>
            <p class="history-content">{{ entry.content }}</p>
          </details>
        </article>
      </section>
    </main>
    
    <BottomNavigation />
  </div>
</template>

<script setup>
import { ref, computed, nextTick, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useHead } from '@vueuse/head'
import BottomNavigation from '../components/BottomNavigation.vue'
import {
  deleteDiary,
  getDiaryReview,
  listDiaries,
  saveDiary as saveDiaryAPI,
  updateDiary
} from '../api'

// 设置页面标题和元数据
useHead({
  title: '记录心情 - RelaMind',
  meta: [
    {
      name: 'description',
      content: '记录你的感想和心情，让 RelaMind 更好地了解你'
    }
  ]
})

const router = useRouter()
const route = useRoute()

// 数据
const diaryContent = ref('')
const selectedMood = ref('')
const selectedTags = ref([])
const tagInput = ref('')
const isSaving = ref(false)
const saveMessage = ref('')
const saveSuccess = ref(false)
const editingDiaryId = ref(null)
const editingDate = ref('')
const diaries = ref([])
watch([() => route.query.entry, () => diaries.value.length], async ([entry]) => {
  if (typeof entry !== 'string') return
  await nextTick()
  document.getElementById(`entry-${entry}`)?.scrollIntoView({ block: 'center' })
}, { flush: 'post' })
const isLoadingDiaries = ref(false)
const diaryLoadError = ref('')
const reviewRanges = [7, 30, 90]
const reviewDays = ref(30)
const reviewQuestion = ref('')
const review = ref(null)
const isReviewing = ref(false)
const reviewError = ref('')

// 心情选项
const moods = [
  { value: 'happy', label: '开心', emoji: '😊' },
  { value: 'excited', label: '兴奋', emoji: '🤩' },
  { value: 'calm', label: '平静', emoji: '😌' },
  { value: 'tired', label: '疲惫', emoji: '😴' },
  { value: 'sad', label: '难过', emoji: '😢' },
  { value: 'anxious', label: '焦虑', emoji: '😰' },
  { value: 'angry', label: '生气', emoji: '😠' },
  { value: 'confused', label: '困惑', emoji: '😕' }
]

// 常用标签
const commonTags = ['工作', '学习', '生活', '情感', '健康', '旅行', '美食', '运动', '思考', '成长']
const moodLabels = {
  happy: '开心',
  excited: '兴奋',
  calm: '平静',
  tired: '疲惫',
  sad: '难过',
  anxious: '焦虑',
  angry: '生气',
  confused: '困惑'
}

// 当前日期
const currentDate = computed(() => {
  const now = new Date()
  const weekdays = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
  return `${now.getFullYear()}年${String(now.getMonth() + 1).padStart(2, '0')}月${String(now.getDate()).padStart(2, '0')}日 ${weekdays[now.getDay()]}`
})

// 添加标签
const addTag = () => {
  const tag = tagInput.value.trim()
  if (tag && !selectedTags.value.includes(tag)) {
    selectedTags.value.push(tag)
    tagInput.value = ''
  }
}

// 添加常用标签
const addCommonTag = (tag) => {
  if (!selectedTags.value.includes(tag)) {
    selectedTags.value.push(tag)
  }
}

// 移除标签
const removeTag = (index) => {
  selectedTags.value.splice(index, 1)
}

const toggleMood = (mood) => {
  selectedMood.value = selectedMood.value === mood ? '' : mood
}

// 清空表单
const clearForm = () => {
  diaryContent.value = ''
  selectedMood.value = ''
  selectedTags.value = []
  tagInput.value = ''
  saveMessage.value = ''
}

// 保存日记
const saveDiary = async () => {
  if (!diaryContent.value.trim()) {
    saveMessage.value = '请输入日记内容'
    saveSuccess.value = false
    return
  }

  isSaving.value = true
  saveMessage.value = ''

  try {
    const diaryData = {
      content: diaryContent.value,
      mood: selectedMood.value || null,
      tags: selectedTags.value.length > 0 ? selectedTags.value : null
    }
    const result = editingDiaryId.value
      ? await updateDiary(editingDiaryId.value, diaryData)
      : await saveDiaryAPI(diaryData)

    if (editingDiaryId.value || result.success) {
      saveSuccess.value = true
      saveMessage.value = editingDiaryId.value
        ? '日记已更新。'
        : result.message || '日记已保存，可以在下方查看或生成回顾。'
      await loadDiaries()
      
      diaryContent.value = ''
      selectedMood.value = ''
      selectedTags.value = []
      tagInput.value = ''
      editingDiaryId.value = null
      editingDate.value = ''
    } else {
      saveSuccess.value = false
      saveMessage.value = result.message || '保存失败，请稍后重试'
    }
  } catch (error) {
    saveSuccess.value = false
    saveMessage.value = '保存失败：' + (error.response?.data?.message || error.message || '网络错误')
  } finally {
    isSaving.value = false
  }
}

const startEdit = (entry) => {
  editingDiaryId.value = entry.id
  editingDate.value = formatDiaryDate(entry.createdAt)
  diaryContent.value = entry.content
  selectedMood.value = entry.mood || ''
  selectedTags.value = [...(entry.tags || [])]
  tagInput.value = ''
  saveMessage.value = ''
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

const cancelEdit = () => {
  editingDiaryId.value = null
  editingDate.value = ''
  clearForm()
}

const loadDiaries = async () => {
  isLoadingDiaries.value = true
  diaryLoadError.value = ''
  try {
    diaries.value = await listDiaries()
  } catch (error) {
    diaryLoadError.value = error.response?.data?.message || error.message || '日记加载失败'
  } finally {
    isLoadingDiaries.value = false
  }
}

const runReview = async () => {
  isReviewing.value = true
  reviewError.value = ''
  try {
    review.value = await getDiaryReview(reviewDays.value, reviewQuestion.value)
  } catch (error) {
    reviewError.value = error.response?.data?.message || error.message || '回顾生成失败'
  } finally {
    isReviewing.value = false
  }
}

const removeDiary = async (entry) => {
  if (!window.confirm(`确定删除 ${formatDiaryDate(entry.createdAt)} 这篇日记吗？`)) return
  try {
    await deleteDiary(entry.id)
    diaries.value = diaries.value.filter(item => item.id !== entry.id)
    if (review.value) review.value = null
    if (editingDiaryId.value === entry.id) cancelEdit()
  } catch (error) {
    diaryLoadError.value = error.response?.data?.message || error.message || '删除失败'
  }
}

const moodLabel = (mood) => mood ? (moodLabels[mood] || mood) : '未标注心情'
const formatDiaryDate = (value) => new Date(value).toLocaleString('zh-CN', {
  year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit'
})
const evidenceDate = (id) => review.value?.evidence?.find(item => item.id === id)?.date || '查看证据'

// 返回主页
const goBack = () => {
  router.push('/')
}

// 页面加载时的提示
onMounted(() => {
  loadDiaries()
})
</script>

<style scoped>
.diary-container {
  width: min(100%, 1120px);
  min-height: 100vh;
  margin: 0 auto;
  padding: 0 32px calc(112px + var(--safe-bottom));
}

.header {
  min-height: 72px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 18px;
}

.diary-heading {
  flex: 1;
  text-align: left;
}

.date-display {
  color: var(--ink-soft);
  font-size: 14px;
}

.main-content-wrapper {
  width: min(100%, 820px);
  margin: 0 auto;
}

.diary-form,
.diary-panel {
  padding: 24px;
  border: 1px solid var(--glass-border);
  border-radius: 8px;
  background: var(--glass-fill);
  box-shadow: var(--shadow-card);
}

.mood-section {
  min-width: 0;
  padding: 0;
  border: 0;
  margin: 0 0 23px;
}

.form-intro {
  margin-bottom: 19px;
}

.section-kicker {
  color: var(--moss);
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 0;
}

.form-intro h2,
.panel-heading h2 {
  margin: 7px 0 0;
  font-size: 22px;
  font-weight: 650;
}

.form-intro p,
.panel-heading p {
  margin: 5px 0 0;
  color: var(--ink-soft);
  font-size: 14px;
  line-height: 1.6;
}

.form-section {
  margin-bottom: 23px;
}

.form-label {
  display: flex;
  align-items: center;
  gap: 9px;
  margin-bottom: 10px;
  color: var(--ink);
  font-size: 14px;
  font-weight: 700;
}

.form-label > span {
  color: var(--ink-faint);
  font-size: 12px;
  font-weight: 400;
}

.mood-selector {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 8px;
  border: 0;
  padding: 0;
  margin: 0;
}

.mood-section legend.form-label {
  padding: 0;
}

.mood-item {
  min-width: 0;
  min-height: 74px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 5px;
  padding: 7px 4px;
  border: 1px solid var(--line);
  border-radius: 8px;
  color: var(--ink-soft);
  background: var(--paper-deep);
  cursor: pointer;
  transition: transform 160ms ease, border-color 160ms ease, background 160ms ease;
}

.mood-item:hover {
  border-color: var(--moss);
}

.mood-item.active {
  border-color: var(--moss);
  color: var(--ink);
  background: var(--moss-soft);
}

.mood-orb {
  width: 35px;
  height: 35px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  background: var(--paper-light);
}

.mood-emoji { font-size: 19px; }
.mood-text { font-size: 12px; }

.mood-hint {
  margin: 8px 0 0;
  color: var(--ink-faint);
  font-size: 12px;
}

.hint-sparkle { margin-right: 5px; color: var(--clay); }

.tags-input {
  min-height: 47px;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 7px;
  padding: 7px 9px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: var(--paper-deep);
}

.tag-list { display: flex; flex-wrap: wrap; gap: 6px; }

.tag-item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 9px;
  border-radius: 999px;
  color: #53664c;
  background: var(--moss-soft);
  font-size: 12px;
}

.tag-remove {
  width: 44px;
  min-height: 44px;
  padding: 0;
  border: 0;
  color: var(--ink-soft);
  background: transparent;
  line-height: 1;
  cursor: pointer;
}

.tag-input {
  min-width: 130px;
  flex: 1;
  padding: 5px;
  border: 0;
  outline: 0;
  color: var(--ink);
  background: transparent;
  font-size: 14px;
}

.common-tags { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 9px; }

.common-tag {
  min-height: 44px;
  padding: 0 12px;
  border: 1px solid var(--line);
  border-radius: 8px;
  color: var(--ink-soft);
  background: var(--paper-deep);
  font-size: 12px;
  cursor: pointer;
}

.common-tag:hover { border-color: rgba(101, 125, 93, 0.33); color: var(--moss-dark); }

.writing-section { margin-top: 22px; }

.diary-textarea {
  width: 100%;
  min-height: 240px;
  padding: 17px 18px;
  resize: vertical;
  border: 1px solid var(--line);
  border-radius: 8px;
  outline: 0;
  color: var(--ink);
  background: var(--paper-deep);
  font-family: inherit;
  font-size: 16px;
  line-height: 1.8;
  transition: border-color 150ms ease, box-shadow 150ms ease;
}

.diary-textarea:focus,
.review-question:focus {
  border-color: var(--moss);
  box-shadow: 0 0 0 3px rgba(166, 228, 184, 0.12);
}

.diary-textarea::placeholder,
.review-question::placeholder { color: var(--ink-faint); }

.writing-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  margin-top: 8px;
  color: var(--ink-soft);
  font-size: 12px;
}

.writing-prompt span { margin-right: 5px; color: var(--clay); }

.form-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 14px; }

.btn {
  min-height: 44px;
  padding: 0 16px;
  border-radius: 8px;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
  transition: transform 150ms ease, background 150ms ease, opacity 150ms ease;
}

.btn:disabled { opacity: 0.52; cursor: not-allowed; }
.btn-primary { border: 0; color: #17221a; background: var(--moss); }
.btn-primary:hover:not(:disabled) { background: #b9efc8; }
.btn-secondary { border: 1px solid var(--line); color: var(--ink-soft); background: transparent; }
.btn-secondary:hover:not(:disabled) { border-color: var(--moss); background: var(--paper-deep); }

.save-message {
  margin-top: 11px;
  padding: 10px 12px;
  border-radius: 12px;
  font-size: 11px;
}
.save-message.success { color: #476044; background: #e8eee3; }
.save-message.error { color: #9e5147; background: #f4e2dd; }

.editing-note {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 17px;
  padding: 10px 12px;
  border-radius: 8px;
  color: var(--ink);
  background: var(--moss-soft);
  font-size: 13px;
}

.editing-note button,
.edit-entry,
.delete-entry {
  min-width: 44px;
  min-height: 44px;
  padding: 3px 7px;
  border: 0;
  color: var(--moss-dark);
  background: transparent;
  font-size: 13px;
  cursor: pointer;
}

.diary-panel { margin-top: 14px; }

.panel-heading,
.review-actions,
.history-entry-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 13px;
}

.panel-heading { margin-bottom: 15px; }
.panel-heading h2 { font-size: 22px; }
.panel-heading p { max-width: 490px; }

.range-selector {
  display: flex;
  flex: 0 0 auto;
  gap: 3px;
  padding: 3px;
  border-radius: 8px;
  background: var(--paper-deep);
}

.range-selector button {
  min-height: 44px;
  padding: 0 10px;
  border: 0;
  border-radius: 6px;
  color: var(--ink-soft);
  background: transparent;
  font-size: 13px;
  cursor: pointer;
}

.range-selector button.active { color: #17221a; background: var(--moss); }

.review-question {
  width: 100%;
  min-height: 61px;
  padding: 11px 13px;
  resize: vertical;
  border: 1px solid var(--line);
  border-radius: 8px;
  outline: 0;
  color: var(--ink);
  background: var(--paper-deep);
  font-size: 15px;
  line-height: 1.6;
}

.review-actions { margin-top: 10px; }
.helper-copy,
.review-disclaimer { margin: 0; color: var(--ink-soft); font-size: 12px; line-height: 1.6; }
.review-error { margin: 10px 0 0; color: var(--clay); font-size: 13px; }

.review-result { margin-top: 16px; padding-top: 14px; border-top: 1px solid var(--line); }
.review-summary,
.mood-summary,
.source-list,
.evidence-meta { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
.review-summary { justify-content: space-between; color: var(--ink); font-size: 13px; }
.review-summary span,
.evidence-meta span { color: var(--ink-soft); font-size: 12px; }
.mood-summary { margin-top: 11px; }
.mood-summary small { flex-basis: 100%; color: var(--ink-faint); font-size: 12px; }

.review-chip,
.history-entry-heading > span {
  padding: 5px 9px;
  border-radius: 6px;
  color: var(--ink);
  background: var(--moss-soft);
  font-size: 12px;
}

.insight-list { display: grid; gap: 8px; margin-top: 12px; }
.insight-card,
.evidence-card,
.history-entry {
  padding: 13px 14px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: var(--paper-deep);
}

.insight-card p,
.evidence-card p,
.history-content {
  margin: 0;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  color: var(--ink);
  font-size: 14px;
  line-height: 1.75;
}

.source-list { margin-top: 8px; color: var(--ink-soft); font-size: 12px; }
.source-list a { color: var(--moss-dark); text-decoration: underline; text-underline-offset: 2px; }
.evidence-list,
.history-entry details { margin-top: 12px; color: var(--ink-soft); font-size: 13px; }
.evidence-list summary,
.history-entry summary { cursor: pointer; }
.evidence-card { margin-top: 8px; }
.evidence-card p { margin-top: 7px; }
.review-disclaimer { margin-top: 11px; }

.history-panel { margin-bottom: 22px; }
.history-entry + .history-entry { margin-top: 8px; }
.history-entry-heading strong { color: var(--ink); font-size: 14px; }
.delete-entry { color: var(--clay); }
.history-tags { margin-top: 7px; color: var(--ink-soft); font-size: 12px; }
.history-content { margin-top: 8px; }
.empty-state { margin: 13px 0 0; color: var(--ink-soft); font-size: 14px; }

@media (max-width: 700px) {
  .diary-container { padding: 0 16px calc(104px + var(--safe-bottom)); }
  .header { min-height: 64px; gap: 9px; }
  .date-display { max-width: 180px; text-align: right; font-size: 12px; }
  .main-content-wrapper { padding-top: 2px; }
  .diary-form,
  .diary-panel { padding: 18px 16px; border-radius: 8px; }
  .mood-selector { grid-template-columns: repeat(4, minmax(0, 1fr)); }
  .mood-item { min-height: 70px; padding: 7px 3px; }
  .mood-orb { width: 34px; height: 34px; }
  .form-intro h2 { font-size: 21px; }
  .diary-textarea { min-height: 210px; padding: 14px; font-size: 16px; }
  .panel-heading { align-items: flex-start; flex-direction: column; }
  .range-selector { align-self: flex-start; }
  .helper-copy { max-width: none; }
  .history-entry-heading { flex-wrap: wrap; justify-content: flex-start; }
  .delete-entry { margin-left: auto; }
}

@media (max-width: 430px) {
  .diary-container { padding-right: 14px; padding-left: 14px; }
  .writing-meta { align-items: flex-start; flex-direction: column; }
  .review-actions { align-items: flex-start; flex-direction: column; }
  .review-actions .btn { align-self: flex-end; }
}

.diary-container .diary-form,
.diary-container .diary-panel {
  border-color: var(--glass-border);
  background: var(--glass-fill);
  box-shadow: var(--shadow-card);
}

.diary-container .form-label,
.diary-container .review-summary,
.diary-container .history-entry-heading strong {
  color: var(--ink);
}

.diary-container .section-kicker,
.diary-container .hint-sparkle {
  color: var(--moss);
}

.diary-container .form-label > span,
.diary-container .mood-hint,
.diary-container .mood-summary small,
.diary-container .source-list,
.diary-container .evidence-meta span,
.diary-container .helper-copy,
.diary-container .review-disclaimer,
.diary-container .empty-state {
  color: var(--ink-faint);
}

.diary-container .mood-item {
  border-color: var(--line);
  color: var(--ink-soft);
  background: var(--paper-deep);
}

.diary-container .mood-item:hover { border-color: var(--moss); }

.diary-container .mood-item.active {
  border-color: var(--moss);
  color: var(--ink);
  background: var(--moss-soft);
}

.diary-container .mood-orb { background: var(--paper-light); }

.diary-container .tags-input,
.diary-container .diary-textarea,
.diary-container .review-question {
  border-color: var(--line);
  color: var(--ink);
  background-color: var(--paper-deep);
}

.diary-container .diary-textarea::placeholder,
.diary-container .review-question::placeholder { color: var(--ink-faint); }

.diary-container .tag-item {
  color: var(--ink);
  background: var(--moss-soft);
}

.diary-container .tag-remove,
.diary-container .editing-note button,
.diary-container .edit-entry { color: var(--moss); }

.diary-container .common-tag,
.diary-container .range-selector {
  color: var(--ink-soft);
  border-color: var(--line);
  background: var(--paper-deep);
}

.diary-container .common-tag:hover,
.diary-container .btn-secondary:hover:not(:disabled) {
  border-color: var(--moss);
  color: var(--moss);
  background: var(--paper-light);
}

.diary-container .range-selector button { color: var(--ink-faint); }
.diary-container .range-selector button.active { color: #17221a; background: var(--moss); }

.diary-container .btn-primary {
  color: #17221a;
  background: var(--moss);
}

.diary-container .btn-primary:hover:not(:disabled) { background: #b9efc8; }
.diary-container .btn-secondary { color: var(--ink-soft); }

.diary-container .save-message.success {
  color: var(--moss);
  background: var(--moss-soft);
}

.diary-container .save-message.error {
  color: var(--clay);
  background: var(--clay-soft);
}

.diary-container .editing-note {
  color: var(--ink);
  background: var(--moss-soft);
}

.diary-container .insight-card,
.diary-container .evidence-card,
.diary-container .history-entry {
  border-color: var(--line);
  background: var(--paper-deep);
}

.diary-container .insight-card p,
.diary-container .evidence-card p,
.diary-container .history-content,
.diary-container .review-summary {
  color: var(--ink-soft);
}

.diary-container .review-chip,
.diary-container .history-entry-heading > span {
  color: var(--ink);
  background: var(--moss-soft);
}

.diary-container .source-list a,
.diary-container .editing-note button,
.diary-container .edit-entry { color: var(--moss); }

.diary-container .delete-entry { color: var(--clay); }
</style>
