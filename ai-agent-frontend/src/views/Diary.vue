<template>
  <div class="diary-container">
    <header class="header">
      <button type="button" class="back-button" @click="goBack">返回首页</button>
      <div class="title-section" aria-label="RelaMind">
        <span class="brand-symbol" aria-hidden="true">R</span>
        <span class="brand-name">RELAMIND</span>
      </div>
      <div class="date-display">{{ currentDate }}</div>
    </header>
    
    <main class="main-content-wrapper">
      <section class="hero">
        <div class="hero-copy">
          <div class="eyebrow"><span class="eyebrow-dot"></span> INNER SPACE <span>·</span> 今日自我对话</div>
          <h1 class="hero-title">给心情一个<br /><em>被听见的空间</em></h1>
          <p class="hero-subtitle">不必组织得很好，也不必马上想明白。<br />从此刻真实的感受开始就好。</p>
          <div class="hero-note"><span aria-hidden="true">✦</span> {{ currentDate }}</div>
        </div>
        <div class="hero-visual" aria-hidden="true">
          <span class="star star-one"></span>
          <span class="star star-two"></span>
          <span class="star star-three"></span>
          <span class="orbit orbit-outer"></span>
          <span class="orbit orbit-inner"></span>
          <span class="moon-glow"></span>
          <span class="moon-core"></span>
        </div>
      </section>

      <section class="diary-form">
        <div v-if="editingDiaryId" class="editing-note">
          正在修改 {{ editingDate }} 的日记
          <button type="button" @click="cancelEdit">取消修改</button>
        </div>
        <div class="form-intro">
          <span class="section-kicker">01 <span>/</span> CHECK IN</span>
          <h2>此刻的你，感觉如何？</h2>
          <p>选择一个最贴近现在的心情，然后把想说的话留下来。</p>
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
            <span v-else>{{ editingDiaryId ? '保存修改' : '💾 保存日记' }}</span>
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
    </main>
    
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

/* RelaMind diary: a calm, luminous writing space */
.diary-container {
  isolation: isolate;
  color: #f3f1fb;
  background:
    radial-gradient(ellipse at 10% 8%, rgba(87, 91, 164, 0.22), transparent 35%),
    radial-gradient(ellipse at 92% 34%, rgba(110, 66, 151, 0.16), transparent 32%),
    linear-gradient(145deg, #0b1020 0%, #10172a 48%, #151329 100%);
  font-family: Inter, "PingFang SC", "Microsoft YaHei", sans-serif;
}

.diary-container::before {
  position: fixed;
  z-index: -1;
  inset: -20%;
  content: "";
  pointer-events: none;
  background:
    radial-gradient(ellipse at 30% 26%, rgba(132, 120, 255, 0.12), transparent 22%),
    radial-gradient(ellipse at 72% 68%, rgba(103, 196, 215, 0.07), transparent 24%);
  filter: blur(28px);
  animation: aurora-drift 24s ease-in-out infinite alternate;
}

.header {
  position: relative;
  z-index: 1;
  width: min(100%, 1160px);
  box-sizing: border-box;
  align-self: center;
  padding: 20px 28px;
  background: transparent;
  border: 0;
  border-bottom: 1px solid rgba(207, 202, 255, 0.1);
  box-shadow: none;
}

.back-button {
  color: rgba(237, 235, 250, 0.76);
  background: rgba(255, 255, 255, 0.035);
  border: 1px solid rgba(220, 215, 255, 0.14);
  border-radius: 999px;
  padding: 10px 16px;
  font-size: 12px;
  letter-spacing: 0.02em;
  transition: color 180ms ease, border-color 180ms ease, background 180ms ease;
}

.back-button:hover {
  color: #fff;
  transform: none;
  background: rgba(170, 157, 255, 0.11);
  border-color: rgba(198, 185, 255, 0.3);
}

.back-button:before {
  content: "↖";
  margin-right: 9px;
}

.title-section {
  display: flex;
  flex: 0 1 auto;
  align-items: center;
  gap: 9px;
  text-align: left;
}

.brand-symbol {
  display: grid;
  width: 28px;
  height: 28px;
  place-items: center;
  border: 1px solid rgba(209, 199, 255, 0.42);
  border-radius: 50%;
  color: #e3d8ff;
  font-family: Georgia, serif;
  font-size: 17px;
  box-shadow: 0 0 20px rgba(182, 152, 255, 0.16);
}

.brand-name {
  color: rgba(235, 231, 250, 0.76);
  font-size: 10px;
  font-weight: 650;
  letter-spacing: 0.2em;
}

.date-display {
  padding: 8px 13px;
  color: rgba(231, 227, 247, 0.72);
  background: rgba(255, 255, 255, 0.035);
  border: 1px solid rgba(220, 215, 255, 0.12);
  border-radius: 999px;
  font-size: 11px;
  letter-spacing: 0.02em;
}

.main-content-wrapper {
  position: relative;
  z-index: 1;
  width: min(100%, 1056px);
  box-sizing: border-box;
  padding: 38px 28px 76px;
}

.hero {
  position: relative;
  display: flex;
  min-height: 302px;
  box-sizing: border-box;
  align-items: center;
  overflow: hidden;
  padding: 42px 54px;
  border: 1px solid rgba(210, 199, 255, 0.17);
  border-radius: 30px;
  background:
    linear-gradient(112deg, rgba(34, 38, 68, 0.92), rgba(28, 27, 54, 0.74) 55%, rgba(38, 29, 62, 0.8)),
    rgba(20, 23, 40, 0.88);
  box-shadow: 0 24px 80px rgba(3, 5, 18, 0.24), inset 0 1px 0 rgba(255, 255, 255, 0.055);
  animation: card-arrive 760ms cubic-bezier(0.2, 0.7, 0.25, 1) both;
}

.hero::after {
  position: absolute;
  inset: 0;
  content: "";
  pointer-events: none;
  background: linear-gradient(108deg, transparent 28%, rgba(183, 166, 255, 0.045) 70%, transparent);
}

.hero-copy {
  position: relative;
  z-index: 2;
  max-width: 550px;
}

.eyebrow,
.section-kicker {
  display: flex;
  align-items: center;
  gap: 9px;
  color: #c9b6f5;
  font-size: 10px;
  font-weight: 650;
  letter-spacing: 0.16em;
}

.eyebrow > span:not(.eyebrow-dot) {
  opacity: 0.56;
}

.eyebrow-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #b7a2f7;
  box-shadow: 0 0 12px #b7a2f7;
}

.hero-title {
  margin: 22px 0 12px;
  color: #f4f0fc;
  font-family: "Songti SC", "STSong", Georgia, serif;
  font-size: clamp(34px, 5vw, 51px);
  font-weight: 450;
  letter-spacing: 0.045em;
  line-height: 1.32;
}

.hero-title em {
  color: #d4c2ff;
  font-style: normal;
  text-shadow: 0 0 34px rgba(182, 148, 255, 0.18);
}

.hero-subtitle {
  margin: 0;
  color: rgba(228, 225, 243, 0.64);
  font-size: 13px;
  line-height: 1.95;
}

.hero-note {
  margin-top: 24px;
  color: rgba(217, 210, 240, 0.59);
  font-size: 11px;
  letter-spacing: 0.03em;
}

.hero-note span {
  margin-right: 7px;
  color: #d4bbff;
}

.hero-visual {
  position: absolute;
  top: 0;
  right: 3%;
  width: 43%;
  height: 100%;
  opacity: 0.95;
  pointer-events: none;
}

.orbit {
  position: absolute;
  top: 50%;
  left: 52%;
  display: block;
  border: 1px solid rgba(212, 195, 255, 0.2);
  border-radius: 50%;
  transform: translate(-50%, -50%);
}

.orbit-outer {
  width: 260px;
  height: 260px;
  animation: orbit-turn 32s linear infinite;
}

.orbit-outer::before,
.orbit-inner::after {
  position: absolute;
  width: 5px;
  height: 5px;
  content: "";
  border-radius: 50%;
  background: #ddd0ff;
  box-shadow: 0 0 14px 4px rgba(206, 185, 255, 0.65);
}

.orbit-outer::before {
  top: 33px;
  left: 34px;
}

.orbit-inner {
  width: 186px;
  height: 186px;
  border-color: rgba(189, 181, 235, 0.15);
  transform: translate(-50%, -50%) rotate(-32deg) scaleY(0.74);
}

.orbit-inner::after {
  right: 15px;
  bottom: 37px;
  width: 4px;
  height: 4px;
  background: #9ed8e8;
  box-shadow: 0 0 12px 4px rgba(125, 209, 229, 0.52);
}

.moon-glow {
  position: absolute;
  top: 50%;
  left: 52%;
  width: 155px;
  height: 155px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(191, 161, 255, 0.25), rgba(115, 111, 191, 0.11) 40%, transparent 72%);
  filter: blur(8px);
  transform: translate(-50%, -50%);
  animation: moon-breathe 5s ease-in-out infinite;
}

.moon-core {
  position: absolute;
  top: 50%;
  left: 52%;
  width: 78px;
  height: 78px;
  border-radius: 50%;
  background:
    radial-gradient(circle at 34% 28%, rgba(255, 255, 255, 0.95), transparent 8%),
    radial-gradient(circle at 38% 34%, #e4d8ff 0%, #bea8f0 28%, #7e80b7 64%, #505681 100%);
  box-shadow: 0 0 52px rgba(174, 150, 245, 0.38), inset -12px -12px 24px rgba(28, 28, 65, 0.3);
  transform: translate(-50%, -50%);
  animation: moon-breathe 5s ease-in-out infinite;
}

.star {
  position: absolute;
  width: 3px;
  height: 3px;
  border-radius: 50%;
  background: #e9e1ff;
  box-shadow: 0 0 11px 3px rgba(222, 211, 255, 0.38);
  animation: star-glimmer 3s ease-in-out infinite alternate;
}

.star-one { top: 22%; left: 18%; }
.star-two { right: 10%; top: 34%; animation-delay: 900ms; }
.star-three { bottom: 20%; left: 29%; width: 2px; height: 2px; animation-delay: 1500ms; }

.diary-form,
.diary-panel {
  box-sizing: border-box;
  margin-top: 22px;
  padding: 34px 40px;
  border: 1px solid rgba(205, 197, 240, 0.14);
  border-radius: 26px;
  background: linear-gradient(145deg, rgba(27, 31, 52, 0.82), rgba(22, 25, 44, 0.78));
  box-shadow: 0 22px 70px rgba(2, 5, 18, 0.2), inset 0 1px 0 rgba(255, 255, 255, 0.035);
  backdrop-filter: blur(20px);
  animation: card-arrive 820ms 90ms cubic-bezier(0.2, 0.7, 0.25, 1) both;
}

.form-intro {
  margin-bottom: 28px;
}

.section-kicker {
  color: #b8a4e8;
  font-size: 9px;
  letter-spacing: 0.18em;
}

.section-kicker span {
  color: rgba(200, 192, 225, 0.4);
}

.form-intro h2 {
  margin: 11px 0 6px;
  color: #f2effa;
  font-family: "Songti SC", "STSong", Georgia, serif;
  font-size: 25px;
  font-weight: 500;
  letter-spacing: 0.025em;
}

.form-intro p {
  margin: 0;
  color: rgba(222, 219, 238, 0.58);
  font-size: 12px;
  line-height: 1.7;
}

.form-section {
  margin: 0 0 29px;
}

.mood-section {
  min-width: 0;
  padding: 0;
  border: 0;
}

.form-label {
  margin-bottom: 13px;
  color: rgba(240, 237, 250, 0.9);
  font-size: 13px;
  font-weight: 570;
  letter-spacing: 0.025em;
}

.form-label span {
  margin-left: 6px;
  color: rgba(201, 194, 222, 0.43);
  font-size: 10px;
  font-weight: 400;
}

.mood-selector {
  display: grid;
  grid-template-columns: repeat(8, minmax(0, 1fr));
  gap: 10px;
}

.mood-item {
  --mood-tone: #b9a3ed;
  display: flex;
  min-width: 0;
  min-height: 93px;
  box-sizing: border-box;
  align-items: center;
  justify-content: center;
  gap: 9px;
  padding: 12px 8px;
  color: rgba(232, 228, 245, 0.73);
  background: rgba(10, 14, 29, 0.31);
  border: 1px solid rgba(202, 194, 231, 0.11);
  border-radius: 16px;
  font: inherit;
  cursor: pointer;
  flex-direction: column;
  transition: transform 220ms ease, border-color 220ms ease, background 220ms ease, box-shadow 220ms ease;
}

.mood-happy { --mood-tone: #efc77e; }
.mood-excited { --mood-tone: #f39b8e; }
.mood-calm { --mood-tone: #91c9c2; }
.mood-tired { --mood-tone: #a4b0d6; }
.mood-sad { --mood-tone: #92a9e4; }
.mood-anxious { --mood-tone: #c1a4ed; }
.mood-angry { --mood-tone: #ed918c; }
.mood-confused { --mood-tone: #d0b77e; }

.mood-item:hover {
  transform: translateY(-3px);
  border-color: color-mix(in srgb, var(--mood-tone) 45%, transparent);
  background: rgba(255, 255, 255, 0.045);
}

.mood-item.active {
  color: #fff;
  border-color: color-mix(in srgb, var(--mood-tone) 58%, transparent);
  background: color-mix(in srgb, var(--mood-tone) 11%, rgba(18, 20, 39, 0.9));
  box-shadow: 0 0 28px color-mix(in srgb, var(--mood-tone) 14%, transparent), inset 0 0 18px color-mix(in srgb, var(--mood-tone) 7%, transparent);
}

.mood-item:focus-visible,
.common-tag:focus-visible,
.tag-remove:focus-visible,
.btn:focus-visible,
.back-button:focus-visible,
.range-selector button:focus-visible {
  outline: 2px solid #c9b4ff;
  outline-offset: 3px;
}

.mood-orb {
  display: grid;
  width: 39px;
  height: 39px;
  place-items: center;
  border: 1px solid color-mix(in srgb, var(--mood-tone) 20%, transparent);
  border-radius: 50%;
  background: radial-gradient(circle at 35% 25%, color-mix(in srgb, var(--mood-tone) 19%, transparent), rgba(18, 20, 37, 0.72) 75%);
  transition: box-shadow 220ms ease, transform 220ms ease;
}

.mood-item.active .mood-orb {
  box-shadow: 0 0 18px color-mix(in srgb, var(--mood-tone) 35%, transparent);
  transform: scale(1.06);
}

.mood-emoji {
  margin: 0;
  font-size: 19px;
  filter: saturate(0.82);
}

.mood-text {
  color: inherit;
  font-size: 11px;
}

.mood-hint {
  display: flex;
  align-items: center;
  gap: 8px;
  min-height: 19px;
  margin: 12px 0 0;
  color: rgba(208, 201, 228, 0.53);
  font-size: 11px;
}

.hint-sparkle {
  color: #bba4f1;
  font-size: 12px;
}

.tags-input {
  min-height: 48px;
  padding: 8px 12px;
  background: rgba(10, 14, 29, 0.38);
  border: 1px solid rgba(202, 194, 231, 0.13);
  border-radius: 13px;
  transition: border-color 180ms ease, box-shadow 180ms ease;
}

.tags-input:focus-within {
  border-color: rgba(190, 169, 241, 0.5);
  box-shadow: 0 0 0 3px rgba(172, 144, 235, 0.08);
}

.tag-item {
  padding: 6px 9px 6px 12px;
  color: #ddd3f5;
  background: rgba(169, 143, 226, 0.14);
  border: 1px solid rgba(190, 168, 237, 0.22);
  border-radius: 999px;
  font-size: 11px;
}

.tag-remove {
  display: inline-grid;
  width: 17px;
  height: 17px;
  place-items: center;
  margin-left: 5px;
  padding: 0;
  color: inherit;
  background: transparent;
  border: 0;
  cursor: pointer;
}

.tag-input {
  color: #f4f0fb;
  font-size: 12px;
}

.tag-input::placeholder,
.diary-textarea::placeholder,
.review-question::placeholder {
  color: rgba(199, 195, 218, 0.36);
}

.common-tags {
  gap: 7px;
  margin-top: 10px;
}

.common-tag {
  padding: 6px 10px;
  color: rgba(220, 215, 236, 0.62);
  background: transparent;
  border: 1px solid rgba(201, 193, 229, 0.1);
  border-radius: 999px;
  font: inherit;
  font-size: 10px;
  cursor: pointer;
  transition: color 180ms ease, border-color 180ms ease, background 180ms ease;
}

.common-tag:hover {
  color: #e9dfff;
  background: rgba(166, 143, 219, 0.1);
  border-color: rgba(201, 177, 244, 0.3);
}

.diary-textarea {
  display: block;
  min-height: 250px;
  box-sizing: border-box;
  padding: 21px 22px;
  color: #f0edf8;
  background:
    linear-gradient(145deg, rgba(9, 13, 27, 0.64), rgba(18, 18, 39, 0.58)),
    rgba(12, 15, 29, 0.72);
  border: 1px solid rgba(202, 194, 231, 0.14);
  border-radius: 17px;
  font-family: "Songti SC", "STSong", Georgia, serif;
  font-size: 15px;
  line-height: 1.95;
  resize: vertical;
  transition: border-color 200ms ease, box-shadow 200ms ease, background 200ms ease;
}

.diary-textarea:focus,
.review-question:focus {
  border-color: rgba(192, 168, 244, 0.5);
  background-color: rgba(14, 17, 34, 0.88);
  box-shadow: 0 0 0 4px rgba(168, 143, 228, 0.075), 0 10px 30px rgba(4, 5, 17, 0.12);
}

.writing-meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-top: 10px;
}

.writing-prompt {
  color: rgba(204, 198, 224, 0.5);
  font-size: 10px;
}

.writing-prompt span {
  margin-right: 5px;
  color: #bba6ec;
  font-size: 13px;
}

.char-count {
  margin: 0;
  color: rgba(205, 198, 227, 0.46);
  font-size: 10px;
}

.form-actions {
  justify-content: space-between;
  align-items: center;
  padding-top: 18px;
  border-top: 1px solid rgba(205, 197, 234, 0.09);
}

.btn {
  padding: 12px 18px;
  border-radius: 12px;
  font-size: 12px;
  letter-spacing: 0.02em;
}

.btn-secondary {
  color: rgba(229, 224, 244, 0.7);
  background: rgba(255, 255, 255, 0.035);
  border: 1px solid rgba(208, 200, 235, 0.14);
}

.btn-secondary:hover:not(:disabled) {
  background: rgba(182, 163, 229, 0.09);
  border-color: rgba(208, 187, 250, 0.26);
}

.btn-primary {
  padding-inline: 22px;
  color: #fff;
  background: linear-gradient(115deg, #9882d9, #7664ba 58%, #8f70bd);
  border: 1px solid rgba(227, 214, 255, 0.2);
  box-shadow: 0 8px 23px rgba(110, 83, 177, 0.24), inset 0 1px 0 rgba(255, 255, 255, 0.19);
}

.btn-primary:hover:not(:disabled) {
  box-shadow: 0 10px 28px rgba(128, 97, 199, 0.34), inset 0 1px 0 rgba(255, 255, 255, 0.25);
  transform: translateY(-1px);
}

.save-message {
  border-radius: 12px;
}

.diary-panel {
  margin-top: 18px;
  padding: 28px 34px;
  border-radius: 22px;
}

.panel-heading h2 {
  color: #f1edf9;
  font-family: "Songti SC", "STSong", Georgia, serif;
  font-size: 21px;
  font-weight: 500;
  letter-spacing: 0.02em;
}

.panel-heading p,
.helper-copy,
.review-disclaimer {
  color: rgba(214, 210, 231, 0.52);
  font-size: 11px;
  line-height: 1.7;
}

.range-selector {
  background: rgba(8, 11, 24, 0.6);
  border: 1px solid rgba(201, 193, 231, 0.08);
  border-radius: 999px;
}

.range-selector button {
  color: rgba(218, 214, 236, 0.57);
  font-size: 11px;
}

.range-selector button.active {
  color: #f4efff;
  background: rgba(156, 132, 215, 0.37);
}

.review-question {
  padding: 14px 15px;
  color: #f0edf8;
  background: rgba(9, 13, 27, 0.54);
  border-color: rgba(202, 194, 231, 0.14);
  border-radius: 13px;
  font-size: 12px;
  line-height: 1.7;
}

.review-actions {
  gap: 14px;
}

.insight-card,
.evidence-card,
.history-entry {
  background: rgba(9, 13, 27, 0.35);
  border-color: rgba(205, 197, 234, 0.1);
  border-radius: 14px;
}

.history-entry-heading strong {
  color: #eae5f5;
  font-size: 12px;
}

.history-entry-heading > span,
.review-chip {
  color: #d6c9f4;
  background: rgba(165, 141, 220, 0.12);
  border: 1px solid rgba(193, 170, 240, 0.14);
}

.edit-entry,
.delete-entry {
  font-size: 11px;
}

.edit-entry { color: #c6b4ee; }
.delete-entry { color: #e3a8b2; }

.history-tags,
.history-entry details,
.empty-state {
  color: rgba(215, 210, 231, 0.58);
}

.footer-container {
  position: relative;
  z-index: 1;
  margin-top: auto;
}

.footer-container :deep(.app-footer) {
  background: rgba(10, 13, 26, 0.6);
  border-top-color: rgba(205, 197, 234, 0.1);
}

@keyframes card-arrive {
  from { opacity: 0; transform: translateY(12px); }
  to { opacity: 1; transform: translateY(0); }
}

@keyframes aurora-drift {
  from { transform: translate3d(-1.5%, -1%, 0) scale(1); }
  to { transform: translate3d(1.5%, 1%, 0) scale(1.05); }
}

@keyframes moon-breathe {
  0%, 100% { filter: brightness(0.96); }
  50% { filter: brightness(1.12); }
}

@keyframes orbit-turn {
  from { transform: translate(-50%, -50%) rotate(0deg); }
  to { transform: translate(-50%, -50%) rotate(360deg); }
}

@keyframes star-glimmer {
  from { opacity: 0.45; transform: scale(0.8); }
  to { opacity: 1; transform: scale(1.35); }
}

@media (max-width: 800px) {
  .main-content-wrapper {
    padding: 24px 18px 54px;
  }

  .hero {
    min-height: 270px;
    padding: 34px 32px;
  }

  .hero-visual {
    right: -12%;
    width: 55%;
    opacity: 0.58;
  }

  .hero-copy {
    max-width: 76%;
  }

  .mood-selector {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }

  .mood-item {
    min-height: 82px;
  }
}

@media (max-width: 560px) {
  .header {
    padding: 15px 17px;
  }

  .back-button {
    padding: 9px 11px;
    font-size: 10px;
  }

  .title-section {
    gap: 6px;
  }

  .brand-symbol {
    width: 24px;
    height: 24px;
    font-size: 14px;
  }

  .brand-name {
    font-size: 8px;
    letter-spacing: 0.13em;
  }

  .date-display {
    max-width: 106px;
    padding: 7px 9px;
    overflow: hidden;
    font-size: 9px;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .main-content-wrapper {
    padding: 18px 13px 42px;
  }

  .hero {
    min-height: 280px;
    padding: 30px 23px;
    border-radius: 24px;
  }

  .hero-copy {
    max-width: 88%;
  }

  .hero-title {
    font-size: 35px;
  }

  .hero-subtitle {
    font-size: 11px;
  }

  .hero-visual {
    right: -36%;
    width: 75%;
    opacity: 0.37;
  }

  .orbit-outer {
    width: 215px;
    height: 215px;
  }

  .orbit-inner {
    width: 158px;
    height: 158px;
  }

  .moon-core {
    width: 64px;
    height: 64px;
  }

  .diary-form,
  .diary-panel {
    margin-top: 14px;
    padding: 24px 18px;
    border-radius: 20px;
  }

  .form-intro h2 {
    font-size: 22px;
  }

  .mood-selector {
    gap: 7px;
  }

  .mood-item {
    min-height: 76px;
    padding: 9px 4px;
    border-radius: 13px;
  }

  .mood-orb {
    width: 34px;
    height: 34px;
  }

  .mood-emoji {
    font-size: 17px;
  }

  .mood-text {
    font-size: 10px;
  }

  .diary-textarea {
    min-height: 220px;
    padding: 17px;
    font-size: 14px;
  }

  .writing-prompt {
    max-width: 70%;
    line-height: 1.5;
  }

  .panel-heading,
  .review-actions {
    align-items: flex-start;
    flex-direction: column;
  }

  .history-entry-heading {
    flex-wrap: wrap;
  }
}

@media (prefers-reduced-motion: reduce) {
  .diary-container::before,
  .hero,
  .diary-form,
  .diary-panel,
  .moon-core,
  .moon-glow,
  .orbit-outer,
  .star {
    animation: none;
  }

  .mood-item,
  .btn,
  .back-button {
    transition: none;
  }
}
</style>

