<template>
  <div class="diary-container">
    <div class="header">
      <div class="back-button" @click="goBack">返回</div>
      <div class="title-section">
        <h1 class="title">📝 记录心情</h1>
        <div class="subtitle">记录你的感想和心情，让 RelaMind 更好地了解你</div>
      </div>
      <div class="date-display">{{ currentDate }}</div>
    </div>
    
    <div class="main-content-wrapper">
      <div class="diary-form">
        <div v-if="editingDiaryId" class="editing-note">
          正在修改 {{ editingDate }} 的日记
          <button type="button" @click="cancelEdit">取消修改</button>
        </div>
        <!-- 心情选择 -->
        <div class="form-section">
          <label class="form-label">今天的心情</label>
          <div class="mood-selector">
            <div 
              v-for="mood in moods" 
              :key="mood.value"
              class="mood-item"
              :class="{ active: selectedMood === mood.value }"
              @click="selectedMood = mood.value"
            >
              <span class="mood-emoji">{{ mood.emoji }}</span>
              <span class="mood-text">{{ mood.label }}</span>
            </div>
          </div>
        </div>

        <!-- 标签选择 -->
        <div class="form-section">
          <label class="form-label">标签（可选）</label>
          <div class="tags-input">
            <div class="tag-list">
              <span 
                v-for="(tag, index) in selectedTags" 
                :key="index"
                class="tag-item"
              >
                {{ tag }}
                <span class="tag-remove" @click="removeTag(index)">×</span>
              </span>
            </div>
            <input 
              v-model="tagInput"
              type="text"
              class="tag-input"
              placeholder="输入标签后按回车添加"
              @keyup.enter="addTag"
            />
          </div>
          <div class="common-tags">
            <span 
              v-for="tag in commonTags" 
              :key="tag"
              class="common-tag"
              @click="addCommonTag(tag)"
            >
              {{ tag }}
            </span>
          </div>
        </div>

        <!-- 日记内容 -->
        <div class="form-section">
          <label class="form-label">记录你的感想</label>
          <textarea
            v-model="diaryContent"
            class="diary-textarea"
            placeholder="今天发生了什么？你有什么感想？记录下来，让 RelaMind 帮你回顾和分析..."
            rows="12"
          ></textarea>
          <div class="char-count">{{ diaryContent.length }} 字</div>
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
            <span v-else>{{ editingDiaryId ? '保存修改' : '💾 保存日记' }}</span>
          </button>
        </div>

        <!-- 保存提示 -->
        <div v-if="saveMessage" :class="['save-message', saveSuccess ? 'success' : 'error']">
          {{ saveMessage }}
        </div>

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
        <article v-for="entry in diaries" :key="entry.id" class="history-entry">
          <div class="history-entry-heading">
            <strong>{{ formatDiaryDate(entry.createdAt) }}</strong>
            <span>{{ moodLabel(entry.mood) }}</span>
            <button type="button" class="edit-entry" @click="startEdit(entry)">编辑</button>
            <button type="button" class="delete-entry" @click="removeDiary(entry)">删除</button>
          </div>
          <div v-if="entry.tags?.length" class="history-tags">{{ entry.tags.join(' · ') }}</div>
          <details>
            <summary>查看日记内容</summary>
            <p class="history-content">{{ entry.content }}</p>
          </details>
        </article>
      </section>
      </div>
    </div>
    
    <div class="footer-container">
      <AppFooter />
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { useHead } from '@vueuse/head'
import AppFooter from '../components/AppFooter.vue'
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
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  width: 100%;
  margin: 0;
  padding: 0;
  background: #1a1d29;
  background-image: 
    radial-gradient(circle at 20% 30%, rgba(102, 126, 234, 0.08) 0%, transparent 50%),
    radial-gradient(circle at 80% 70%, rgba(118, 75, 162, 0.08) 0%, transparent 50%),
    radial-gradient(circle at 50% 50%, rgba(240, 147, 251, 0.05) 0%, transparent 60%),
    linear-gradient(135deg, #1a1d29 0%, #252936 50%, #1f2330 100%);
  background-attachment: fixed;
  position: relative;
  overflow-x: hidden;
}

.header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20px 24px;
  background: rgba(26, 29, 41, 0.85);
  backdrop-filter: blur(20px) saturate(180%);
  box-shadow: 0 4px 30px rgba(0, 0, 0, 0.3);
  position: sticky;
  top: 0;
  z-index: 10;
  border-bottom: 1px solid rgba(102, 126, 234, 0.15);
}

.back-button {
  font-size: 16px;
  cursor: pointer;
  color: rgba(255, 255, 255, 0.8);
  padding: 8px 16px;
  border-radius: 8px;
  background: rgba(102, 126, 234, 0.1);
  border: 1px solid rgba(102, 126, 234, 0.2);
  transition: all 0.3s ease;
}

.back-button:hover {
  color: rgba(255, 255, 255, 1);
  background: rgba(102, 126, 234, 0.2);
  transform: translateX(-4px);
}

.back-button:before {
  content: '←';
  margin-right: 6px;
}

.title-section {
  flex: 1;
  text-align: center;
}

.title {
  font-size: 28px;
  font-weight: 700;
  margin: 0;
  background: linear-gradient(135deg, #a8b5ff 0%, #c084fc 100%);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
  background-clip: text;
}

.subtitle {
  font-size: 13px;
  color: rgba(255, 255, 255, 0.6);
  margin-top: 4px;
}

.date-display {
  font-size: 14px;
  color: rgba(255, 255, 255, 0.7);
  padding: 6px 12px;
  background: rgba(102, 126, 234, 0.1);
  border-radius: 6px;
  border: 1px solid rgba(102, 126, 234, 0.2);
}

.main-content-wrapper {
  width: 100%;
  max-width: 800px;
  margin: 0 auto;
  padding: 40px 24px;
  flex: 1;
}

.diary-form {
  background: rgba(37, 41, 54, 0.8);
  backdrop-filter: blur(20px);
  border-radius: 24px;
  padding: 32px;
  border: 1px solid rgba(102, 126, 234, 0.2);
  box-shadow: 0 20px 60px rgba(0, 0, 0, 0.3);
}

.diary-panel {
  margin-top: 28px;
  padding: 26px;
  background: rgba(37, 41, 54, 0.72);
  border: 1px solid rgba(102, 126, 234, 0.18);
  border-radius: 18px;
}

.panel-heading,
.review-actions,
.history-entry-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}

.panel-heading {
  margin-bottom: 20px;
}

.panel-heading h2 {
  margin: 0;
  color: rgba(255, 255, 255, 0.94);
  font-size: 21px;
}

.panel-heading p,
.helper-copy,
.review-disclaimer {
  color: rgba(255, 255, 255, 0.58);
  font-size: 13px;
  margin: 6px 0 0;
}

.range-selector {
  display: flex;
  gap: 6px;
  padding: 4px;
  border-radius: 10px;
  background: rgba(20, 23, 34, 0.65);
}

.range-selector button {
  padding: 8px 12px;
  border: 0;
  border-radius: 7px;
  color: rgba(255, 255, 255, 0.68);
  background: transparent;
  cursor: pointer;
}

.range-selector button.active {
  color: white;
  background: rgba(102, 126, 234, 0.38);
}

.review-question {
  width: 100%;
  box-sizing: border-box;
  padding: 12px 14px;
  border: 1px solid rgba(102, 126, 234, 0.28);
  border-radius: 10px;
  resize: vertical;
  background: rgba(20, 23, 34, 0.62);
  color: rgba(255, 255, 255, 0.9);
  font: inherit;
}

.review-actions {
  margin-top: 14px;
}

.review-error {
  color: #ff9a9a;
  margin: 14px 0 0;
}

.editing-note {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 20px;
  padding: 10px 12px;
  border-radius: 9px;
  background: rgba(102, 126, 234, 0.14);
  color: rgba(255, 255, 255, 0.85);
  font-size: 13px;
}

.editing-note button,
.edit-entry {
  border: 0;
  background: transparent;
  color: #b8c2ff;
  cursor: pointer;
}

.review-result {
  margin-top: 22px;
  padding-top: 18px;
  border-top: 1px solid rgba(255, 255, 255, 0.1);
}

.review-summary,
.mood-summary,
.source-list,
.evidence-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.review-summary {
  justify-content: space-between;
  color: rgba(255, 255, 255, 0.86);
}

.review-summary span,
.evidence-meta span {
  color: rgba(255, 255, 255, 0.58);
  font-size: 13px;
}

.mood-summary {
  margin-top: 16px;
}

.mood-summary small {
  flex-basis: 100%;
  color: rgba(255, 255, 255, 0.52);
}

.review-chip,
.history-entry-heading > span {
  padding: 5px 9px;
  border-radius: 999px;
  background: rgba(102, 126, 234, 0.16);
  color: rgba(221, 226, 255, 0.9);
  font-size: 12px;
}

.insight-list {
  display: grid;
  gap: 10px;
  margin-top: 16px;
}

.insight-card,
.evidence-card,
.history-entry {
  padding: 14px;
  border-radius: 12px;
  background: rgba(20, 23, 34, 0.48);
  border: 1px solid rgba(255, 255, 255, 0.08);
}

.insight-card p,
.evidence-card p,
.history-content {
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  color: rgba(255, 255, 255, 0.84);
  margin: 0;
  line-height: 1.7;
}

.source-list {
  margin-top: 10px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.54);
}

.source-list a {
  color: #b8c2ff;
  text-decoration: underline;
  text-underline-offset: 3px;
}

.evidence-list,
.history-entry details {
  margin-top: 16px;
  color: rgba(255, 255, 255, 0.78);
}

.evidence-list summary,
.history-entry summary {
  cursor: pointer;
  padding: 5px 0;
}

.evidence-card {
  margin-top: 9px;
}

.evidence-card p {
  margin-top: 8px;
  font-size: 13px;
}

.review-disclaimer {
  margin-top: 16px;
}

.history-panel {
  margin-top: 20px;
}

.history-entry + .history-entry {
  margin-top: 10px;
}

.history-entry-heading strong {
  color: rgba(255, 255, 255, 0.88);
}

.delete-entry {
  margin-left: auto;
  border: 0;
  background: transparent;
  color: #ffaaaa;
  cursor: pointer;
}

.history-tags {
  margin-top: 8px;
  color: rgba(255, 255, 255, 0.53);
  font-size: 12px;
}

.history-content {
  margin-top: 8px;
}

.empty-state {
  color: rgba(255, 255, 255, 0.62);
  margin: 16px 0 0;
}

.form-section {
  margin-bottom: 32px;
}

.form-label {
  display: block;
  font-size: 16px;
  font-weight: 600;
  color: rgba(255, 255, 255, 0.9);
  margin-bottom: 16px;
}

.mood-selector {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}

.mood-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 16px;
  background: rgba(102, 126, 234, 0.05);
  border: 2px solid rgba(102, 126, 234, 0.2);
  border-radius: 12px;
  cursor: pointer;
  transition: all 0.3s ease;
}

.mood-item:hover {
  background: rgba(102, 126, 234, 0.1);
  border-color: rgba(102, 126, 234, 0.4);
  transform: translateY(-2px);
}

.mood-item.active {
  background: rgba(102, 126, 234, 0.2);
  border-color: rgba(102, 126, 234, 0.6);
  box-shadow: 0 4px 12px rgba(102, 126, 234, 0.3);
}

.mood-emoji {
  font-size: 32px;
  margin-bottom: 8px;
}

.mood-text {
  font-size: 12px;
  color: rgba(255, 255, 255, 0.8);
}

.tags-input {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  padding: 12px;
  background: rgba(37, 41, 54, 0.6);
  border: 1px solid rgba(102, 126, 234, 0.3);
  border-radius: 12px;
  min-height: 50px;
}

.tag-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.tag-item {
  display: inline-flex;
  align-items: center;
  padding: 6px 12px;
  background: rgba(102, 126, 234, 0.2);
  border: 1px solid rgba(102, 126, 234, 0.4);
  border-radius: 20px;
  font-size: 13px;
  color: rgba(255, 255, 255, 0.9);
}

.tag-remove {
  margin-left: 6px;
  cursor: pointer;
  font-size: 16px;
  line-height: 1;
  opacity: 0.7;
}

.tag-remove:hover {
  opacity: 1;
}

.tag-input {
  flex: 1;
  min-width: 120px;
  background: transparent;
  border: none;
  outline: none;
  color: rgba(255, 255, 255, 0.9);
  font-size: 14px;
}

.tag-input::placeholder {
  color: rgba(255, 255, 255, 0.4);
}

.common-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 12px;
}

.common-tag {
  padding: 6px 12px;
  background: rgba(102, 126, 234, 0.1);
  border: 1px solid rgba(102, 126, 234, 0.2);
  border-radius: 16px;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.7);
  cursor: pointer;
  transition: all 0.2s ease;
}

.common-tag:hover {
  background: rgba(102, 126, 234, 0.2);
  border-color: rgba(102, 126, 234, 0.4);
  color: rgba(255, 255, 255, 0.9);
}

.diary-textarea {
  width: 100%;
  padding: 16px;
  background: rgba(37, 41, 54, 0.6);
  border: 1px solid rgba(102, 126, 234, 0.3);
  border-radius: 12px;
  color: rgba(255, 255, 255, 0.9);
  font-size: 15px;
  line-height: 1.6;
  resize: vertical;
  outline: none;
  transition: all 0.3s ease;
  font-family: inherit;
}

.diary-textarea:focus {
  border-color: rgba(102, 126, 234, 0.6);
  box-shadow: 0 0 0 3px rgba(102, 126, 234, 0.1);
}

.diary-textarea::placeholder {
  color: rgba(255, 255, 255, 0.4);
}

.char-count {
  text-align: right;
  font-size: 12px;
  color: rgba(255, 255, 255, 0.5);
  margin-top: 8px;
}

.form-actions {
  display: flex;
  gap: 12px;
  justify-content: flex-end;
}

.btn {
  padding: 12px 24px;
  border-radius: 12px;
  font-size: 15px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.3s ease;
  border: none;
  outline: none;
}

.btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

.btn-secondary {
  background: rgba(255, 255, 255, 0.1);
  color: rgba(255, 255, 255, 0.8);
  border: 1px solid rgba(255, 255, 255, 0.2);
}

.btn-secondary:hover:not(:disabled) {
  background: rgba(255, 255, 255, 0.15);
}

.btn-primary {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: white;
  box-shadow: 0 4px 12px rgba(102, 126, 234, 0.3);
}

.btn-primary:hover:not(:disabled) {
  box-shadow: 0 6px 16px rgba(102, 126, 234, 0.4);
  transform: translateY(-2px);
}

.save-message {
  margin-top: 16px;
  padding: 12px 16px;
  border-radius: 8px;
  font-size: 14px;
  text-align: center;
}

.save-message.success {
  background: rgba(16, 185, 129, 0.2);
  border: 1px solid rgba(16, 185, 129, 0.4);
  color: rgba(16, 185, 129, 1);
}

.save-message.error {
  background: rgba(239, 68, 68, 0.2);
  border: 1px solid rgba(239, 68, 68, 0.4);
  color: rgba(239, 68, 68, 1);
}

.footer-container {
  margin-top: auto;
}

.footer-container :deep(.app-footer) {
  background: rgba(26, 29, 41, 0.85);
  backdrop-filter: blur(20px) saturate(180%);
  color: rgba(255, 255, 255, 0.7);
  border-top: 1px solid rgba(102, 126, 234, 0.2);
}

/* 响应式 */
@media (max-width: 768px) {
  .mood-selector {
    grid-template-columns: repeat(4, 1fr);
    gap: 8px;
  }
  
  .mood-item {
    padding: 12px;
  }
  
  .mood-emoji {
    font-size: 24px;
  }
  
  .diary-form {
    padding: 24px;
  }

  .diary-panel {
    padding: 20px;
  }

  .panel-heading,
  .review-actions {
    align-items: flex-start;
    flex-direction: column;
  }
  
  .header {
    flex-wrap: wrap;
  }
  
  .date-display {
    width: 100%;
    text-align: center;
    margin-top: 8px;
    order: 3;
  }
}
</style>

