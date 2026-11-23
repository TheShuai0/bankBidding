import '@/uni/shim'
import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import { uiPlugin } from './plugins/ui'
import './styles/global.scss'

const app = createApp(App)
app.use(createPinia())
app.use(router)
app.use(uiPlugin)
app.mount('#app')