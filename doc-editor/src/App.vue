<template>
  <div class="app">
    <!-- 连接配置 -->
    <div v-if="!connected" class="setup-panel">
      <div class="setup-card">
        <h1>DocHub 模板编辑器</h1>
        <p>请输入后端地址和 API Key 以连接服务</p>
        <div class="form-group">
          <label>服务地址</label>
          <input v-model="baseUrl" placeholder="http://localhost:8080" />
        </div>
        <div class="form-group">
          <label>API Key</label>
          <input v-model="apiKey" type="password" placeholder="输入 API Key" />
        </div>
        <button @click="connect" :disabled="!apiKey" class="btn-primary">连接</button>
        <p v-if="connectError" class="error">{{ connectError }}</p>
      </div>
    </div>

    <!-- 主界面 -->
    <div v-else class="editor-layout">
      <!-- 顶栏 -->
      <header class="top-bar">
        <h2>DocHub 模板编辑器</h2>
        <div class="top-bar-right">
          <span class="badge">已连接</span>
          <button @click="disconnect" class="btn-sm">断开</button>
        </div>
      </header>

      <div class="main-content">
        <!-- 左侧：模板列表 -->
        <aside class="sidebar">
          <h3>模板列表</h3>
          <div v-if="loading" class="loading">加载中...</div>
          <div v-else-if="templates.length === 0" class="empty">暂无模板</div>
          <div v-else>
            <div
              v-for="tpl in templates"
              :key="tpl.id"
              :class="['template-item', { active: selectedTemplate?.id === tpl.id }]"
              @click="selectTemplate(tpl)"
            >
              <div class="template-name">{{ tpl.name }}</div>
              <div class="template-meta">{{ tpl.type }} · v{{ tpl.version }}</div>
            </div>
          </div>
        </aside>

        <!-- 中间：编辑面板 -->
        <main class="editor-panel">
          <div v-if="!selectedTemplate" class="placeholder">
            <p>请从左侧选择一个模板开始编辑</p>
          </div>
          <div v-else-if="loadingConfig" class="loading">加载编辑配置...</div>
          <div v-else-if="editorConfig" class="edit-regions">
            <div class="editor-header">
              <h3>{{ editorConfig.templateName }}</h3>
              <span class="badge">{{ editorConfig.templateType }} · v{{ editorConfig.version }}</span>
            </div>

            <div v-for="region in editorConfig.regions" :key="region.id" class="region-card">
              <h4>{{ region.label }}</h4>
              <span class="region-type">{{ region.type }}</span>

              <div class="style-fields">
                <div v-for="(opt, key) in region.styleOptions" :key="key" class="field-group">
                  <label>{{ opt.label }}</label>

                  <!-- select 类型 -->
                  <select
                    v-if="opt.inputType === 'select'"
                    v-model="edits[region.id][key]"
                  >
                    <option v-for="o in opt.options" :key="o" :value="o">{{ o }}</option>
                  </select>

                  <!-- color 类型 -->
                  <input
                    v-else-if="opt.inputType === 'color'"
                    type="color"
                    v-model="edits[region.id][key]"
                  />

                  <!-- number 类型 -->
                  <input
                    v-else-if="opt.inputType === 'number'"
                    type="number"
                    v-model="edits[region.id][key]"
                  />

                  <!-- text 类型 -->
                  <input
                    v-else
                    type="text"
                    v-model="edits[region.id][key]"
                  />
                </div>
              </div>
            </div>

            <!-- 操作按钮 -->
            <div class="actions">
              <button @click="save('overwrite')" class="btn-primary" :disabled="saving">
                {{ saving ? '保存中...' : '保存（覆盖）' }}
              </button>
              <button @click="save('new_version')" class="btn-secondary" :disabled="saving">
                保存为新版本
              </button>
              <button @click="preview" class="btn-accent" :disabled="previewing">
                {{ previewing ? '生成中...' : '预览 PDF' }}
              </button>
            </div>

            <!-- 预览结果 -->
            <div v-if="previewUrl" class="preview-result">
              <h4>预览结果</h4>
              <iframe :src="previewUrl" class="preview-iframe"></iframe>
              <a :href="previewUrl" target="_blank" class="btn-link">在新窗口打开</a>
            </div>
          </div>
        </main>
      </div>
    </div>
  </div>
</template>

<script>
import { reactive, ref } from 'vue'
import axios from 'axios'

export default {
  name: 'App',
  setup() {
    const baseUrl = ref('http://localhost:8080')
    const apiKey = ref('')
    const connected = ref(false)
    const connectError = ref('')
    const templates = ref([])
    const loading = ref(false)
    const selectedTemplate = ref(null)
    const loadingConfig = ref(false)
    const editorConfig = ref(null)
    const edits = reactive({})
    const saving = ref(false)
    const previewing = ref(false)
    const previewUrl = ref('')

    let api = null

    function createApi() {
      api = axios.create({
        baseURL: baseUrl.value,
        headers: { 'X-API-Key': apiKey.value }
      })
    }

    async function connect() {
      connectError.value = ''
      createApi()
      try {
        const res = await api.get('/api/v1/templates')
        connected.value = true
        const data = res.data.data
        templates.value = data?.templates || data || []
      } catch (e) {
        connectError.value = e.response?.data?.message || '连接失败'
      }
    }

    function disconnect() {
      connected.value = false
      selectedTemplate.value = null
      editorConfig.value = null
      previewUrl.value = ''
      templates.value = []
    }

    async function selectTemplate(tpl) {
      selectedTemplate.value = tpl
      editorConfig.value = null
      previewUrl.value = ''
      loadingConfig.value = true

      try {
        const res = await api.get(`/api/v1/editor/config/${tpl.id}`)
        editorConfig.value = res.data.data

        // 初始化 edits 对象
        Object.keys(edits).forEach(k => delete edits[k])
        for (const region of editorConfig.value.regions) {
          edits[region.id] = { ...region.currentStyle }
        }
      } catch (e) {
        alert('加载编辑配置失败: ' + (e.response?.data?.message || e.message))
      } finally {
        loadingConfig.value = false
      }
    }

    async function save(strategy) {
      saving.value = true
      try {
        await api.post('/api/v1/editor/save', {
          templateId: selectedTemplate.value.id,
          saveStrategy: strategy,
          edits: { ...edits }
        })
        alert(strategy === 'overwrite' ? '保存成功' : '已保存为新版本')

        // 刷新模板列表
        const res = await api.get('/api/v1/templates')
        const data = res.data.data
        templates.value = data?.templates || data || []

        if (strategy === 'overwrite') {
          await selectTemplate(selectedTemplate.value)
        }
      } catch (e) {
        alert('保存失败: ' + (e.response?.data?.message || e.message))
      } finally {
        saving.value = false
      }
    }

    async function preview() {
      previewing.value = true
      previewUrl.value = ''
      try {
        const res = await api.post('/api/v1/editor/preview', {
          templateId: selectedTemplate.value.id,
          edits: { ...edits }
        })
        const downloadUrl = res.data.data.downloadUrl
        // 添加 token 参数用于认证
        previewUrl.value = baseUrl.value + downloadUrl + '&token=' + encodeURIComponent(apiKey.value)
      } catch (e) {
        alert('预览失败: ' + (e.response?.data?.message || e.message))
      } finally {
        previewing.value = false
      }
    }

    return {
      baseUrl, apiKey, connected, connectError,
      templates, loading,
      selectedTemplate, loadingConfig, editorConfig, edits,
      saving, previewing, previewUrl,
      connect, disconnect, selectTemplate, save, preview
    }
  }
}
</script>

<style>
* { margin: 0; padding: 0; box-sizing: border-box; }

body {
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
  background: #f5f5f5;
  color: #333;
}

.app { min-height: 100vh; }

/* 连接面板 */
.setup-panel {
  display: flex; align-items: center; justify-content: center;
  min-height: 100vh; padding: 20px;
}
.setup-card {
  background: white; border-radius: 12px; padding: 40px;
  max-width: 420px; width: 100%; box-shadow: 0 4px 24px rgba(0,0,0,0.08);
}
.setup-card h1 { font-size: 24px; margin-bottom: 8px; color: #1a1a2e; }
.setup-card p { color: #666; margin-bottom: 24px; }

.form-group { margin-bottom: 16px; }
.form-group label { display: block; font-size: 14px; font-weight: 500; margin-bottom: 6px; }
.form-group input {
  width: 100%; padding: 10px 12px; border: 1px solid #ddd; border-radius: 8px;
  font-size: 14px; transition: border-color 0.2s;
}
.form-group input:focus { outline: none; border-color: #4F46E5; }

.btn-primary {
  width: 100%; padding: 12px; background: #4F46E5; color: white;
  border: none; border-radius: 8px; font-size: 15px; font-weight: 500;
  cursor: pointer; transition: background 0.2s;
}
.btn-primary:hover { background: #4338CA; }
.btn-primary:disabled { background: #a5a5a5; cursor: not-allowed; }

.error { color: #dc2626; font-size: 14px; margin-top: 12px; }

/* 主布局 */
.editor-layout { display: flex; flex-direction: column; height: 100vh; }

.top-bar {
  display: flex; justify-content: space-between; align-items: center;
  padding: 12px 24px; background: white; border-bottom: 1px solid #e5e5e5;
}
.top-bar h2 { font-size: 18px; color: #1a1a2e; }
.top-bar-right { display: flex; align-items: center; gap: 12px; }

.badge {
  display: inline-block; padding: 3px 10px; border-radius: 12px;
  font-size: 12px; background: #E0E7FF; color: #4F46E5; font-weight: 500;
}

.btn-sm {
  padding: 6px 14px; border: 1px solid #ddd; border-radius: 6px;
  background: white; font-size: 13px; cursor: pointer;
}
.btn-sm:hover { background: #f5f5f5; }

.main-content { display: flex; flex: 1; overflow: hidden; }

/* 侧边栏 */
.sidebar {
  width: 260px; background: white; border-right: 1px solid #e5e5e5;
  padding: 20px; overflow-y: auto;
}
.sidebar h3 { font-size: 15px; margin-bottom: 16px; color: #666; }

.template-item {
  padding: 12px; border-radius: 8px; cursor: pointer;
  margin-bottom: 8px; transition: all 0.15s; border: 1px solid transparent;
}
.template-item:hover { background: #f8f8ff; }
.template-item.active { background: #E0E7FF; border-color: #4F46E5; }
.template-name { font-size: 14px; font-weight: 500; }
.template-meta { font-size: 12px; color: #999; margin-top: 4px; }

/* 编辑面板 */
.editor-panel { flex: 1; padding: 24px; overflow-y: auto; }

.placeholder {
  display: flex; align-items: center; justify-content: center;
  height: 100%; color: #999; font-size: 16px;
}
.loading { text-align: center; padding: 40px; color: #999; }
.empty { text-align: center; padding: 40px; color: #999; }

.editor-header {
  display: flex; align-items: center; gap: 12px;
  margin-bottom: 24px; padding-bottom: 16px; border-bottom: 1px solid #e5e5e5;
}
.editor-header h3 { font-size: 20px; }

.region-card {
  background: white; border-radius: 10px; padding: 20px;
  margin-bottom: 16px; box-shadow: 0 1px 4px rgba(0,0,0,0.05);
}
.region-card h4 { font-size: 15px; margin-bottom: 4px; }
.region-type {
  display: inline-block; font-size: 11px; padding: 2px 8px;
  border-radius: 4px; background: #f0f0f0; color: #666; margin-bottom: 12px;
}

.style-fields { display: grid; grid-template-columns: repeat(auto-fill, minmax(200px, 1fr)); gap: 12px; }

.field-group label {
  display: block; font-size: 13px; font-weight: 500;
  color: #666; margin-bottom: 4px;
}
.field-group input, .field-group select {
  width: 100%; padding: 8px 10px; border: 1px solid #ddd; border-radius: 6px;
  font-size: 13px;
}
.field-group input:focus, .field-group select:focus {
  outline: none; border-color: #4F46E5;
}

.actions {
  display: flex; gap: 12px; margin-top: 24px; padding-top: 16px;
  border-top: 1px solid #e5e5e5;
}

.btn-secondary {
  padding: 10px 20px; background: white; color: #4F46E5;
  border: 1px solid #4F46E5; border-radius: 8px; font-size: 14px;
  cursor: pointer; transition: all 0.2s;
}
.btn-secondary:hover { background: #f0f0ff; }
.btn-secondary:disabled { opacity: 0.5; cursor: not-allowed; }

.btn-accent {
  padding: 10px 20px; background: #059669; color: white;
  border: none; border-radius: 8px; font-size: 14px;
  cursor: pointer; transition: background 0.2s;
}
.btn-accent:hover { background: #047857; }
.btn-accent:disabled { opacity: 0.5; cursor: not-allowed; }

.preview-result {
  margin-top: 24px; background: white; border-radius: 10px;
  padding: 20px; box-shadow: 0 1px 4px rgba(0,0,0,0.05);
}
.preview-result h4 { margin-bottom: 12px; }
.preview-iframe {
  width: 100%; height: 600px; border: 1px solid #ddd; border-radius: 8px;
}
.btn-link {
  display: inline-block; margin-top: 8px; color: #4F46E5;
  font-size: 14px; text-decoration: none;
}
.btn-link:hover { text-decoration: underline; }
</style>
