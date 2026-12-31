import axios from 'axios'

// 根据环境变量设置 API 基础 URL
const API_BASE_URL = process.env.NODE_ENV === 'production' 
 ? '/api' // 生产环境使用相对路径，适用于前后端部署在同一域名下
 : 'http://localhost:8123/api' // 开发环境指向本地后端服务

// 创建axios实例
const request = axios.create({
  baseURL: API_BASE_URL,
  timeout: 60000
})

const connectPostSSE = (url, payload) => {
  const abortController = new AbortController()
  const stream = {
    onmessage: null,
    onerror: null,
    closed: false,
    close() {
      this.closed = true
      abortController.abort()
    }
  }

  const dispatch = frame => {
    let eventName = 'message'
    const dataLines = []
    frame.split(/\r?\n/).forEach(line => {
      if (line.startsWith('event:')) eventName = line.slice(6).trim()
      if (line.startsWith('data:')) dataLines.push(line.slice(5).trimStart())
    })
    if (dataLines.length === 0) return

    try {
      const payload = JSON.parse(dataLines.join('\n'))
      if (payload.type === 'token') {
        stream.onmessage?.({ data: payload.content })
      } else if (payload.type === 'task') {
        stream.ontask?.(payload.content)
      } else if (payload.type === 'done') {
        stream.onmessage?.({ data: '[DONE]' })
      } else if (payload.type === 'error' || eventName === 'error') {
        stream.onerror?.(new Error(payload.content || 'Stream failed'))
      }
    } catch (error) {
      stream.onerror?.(error)
    }
  }

  fetch(`${API_BASE_URL}${url}`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream' },
    body: JSON.stringify(payload),
    signal: abortController.signal
  })
    .then(async response => {
      if (!response.ok) throw new Error(`Request failed (${response.status})`)
      if (!response.body) throw new Error('Streaming response is unavailable')

      const reader = response.body.getReader()
      const decoder = new TextDecoder()
      let buffer = ''
      while (!stream.closed) {
        const { value, done } = await reader.read()
        if (done) break
        buffer += decoder.decode(value, { stream: true })
        buffer = buffer.replace(/\r\n/g, '\n')
        let boundary
        while ((boundary = buffer.indexOf('\n\n')) >= 0) {
          dispatch(buffer.slice(0, boundary))
          buffer = buffer.slice(boundary + 2)
        }
      }
      buffer += decoder.decode()
      if (buffer.trim() && !stream.closed) dispatch(buffer)
    })
    .catch(error => {
      if (!stream.closed) stream.onerror?.(error)
    })

  return stream
}

/**
 * RelaMind 主聊天接口（智能路由）
 * 
 * 功能：
 * - 自动识别意图（普通聊天 / 历史查询 / 工具调用）
 * - 自动选择最合适的处理方式
 * - 支持工具调用和历史记录检索
 * 
 * @param {string} message - 用户消息
 * @param {string} chatId - 会话ID
 * @returns {Object} 可取消的 SSE 连接
 */
export const chatWithRelaMind = (message, chatId, mode = 'AUTO') => {
  return connectPostSSE('/ai/chat', { message, chatId, mode })
}

/**
 * 复杂任务入口
 * 
 * 功能：
 * - 自主规划复杂任务
 * - 多步骤推理和执行
 * 
 * @param {string} message - 用户消息
 * @returns {Object} 可取消的 SSE 连接
 */
export const createTask = async data => (await request.post('/tasks', data)).data
export const listTasks = async () => (await request.get('/tasks')).data
export const getTask = async id => (await request.get(`/tasks/${encodeURIComponent(id)}`)).data
export const approveTask = async (id, version) =>
  (await request.post(`/tasks/${encodeURIComponent(id)}/approval`, { version })).data
export const cancelTask = async id => (await request.post(`/tasks/${encodeURIComponent(id)}/cancel`)).data
export const taskVideoUrl = id => `${API_BASE_URL}/tasks/${encodeURIComponent(id)}/video`
export const watchTask = id => new EventSource(`${API_BASE_URL}/tasks/${encodeURIComponent(id)}/events`)

/**
 * 保存日记记录
 * 
 * @param {Object} diaryData - 日记数据
 * @param {string} diaryData.userId - 用户ID（可选）
 * @param {string} diaryData.content - 日记内容（必填）
 * @param {string} diaryData.mood - 心情（可选）
 * @param {Array<string>} diaryData.tags - 标签列表（可选）
 * @returns {Promise} 保存结果
 */
export const saveDiary = async (diaryData) => {
  try {
    const response = await request.post('/diary/save', diaryData)
    return response.data
  } catch (error) {
    console.error('保存日记失败:', error)
    throw error
  }
}

/**
 * 快速保存日记（只需要内容）
 * 
 * @param {string} content - 日记内容
 * @returns {Promise} 保存结果
 */
export const quickSaveDiary = async (content) => {
  try {
    const response = await request.post('/diary/quick-save', null, {
      params: { content }
    })
    return response.data
  } catch (error) {
    console.error('快速保存日记失败:', error)
    throw error
  }
}

export const listDiaries = async () => {
  const response = await request.get('/diary')
  return response.data
}

export const deleteDiary = async (id) => {
  await request.delete(`/diary/${encodeURIComponent(id)}`)
}

export const updateDiary = async (id, diaryData) => {
  const response = await request.put(`/diary/${encodeURIComponent(id)}`, diaryData)
  return response.data
}

export const getDiaryReview = async (days = 30, question = '') => {
  const response = await request.post('/diary/review', {
    days,
    question: question.trim() || null
  })
  return response.data
}

export const getMemoryVideoStatus = async () => {
  const response = await request.get('/tasks/video-status')
  return response.data
}

export default {
  chatWithRelaMind,
  saveDiary,
  quickSaveDiary,
  listDiaries,
  updateDiary,
  deleteDiary,
  getDiaryReview,
  getMemoryVideoStatus
}
