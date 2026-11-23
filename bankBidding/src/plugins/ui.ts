import type { App } from 'vue'
import UiSlider from '@/components/uni/UiSlider.vue'

/** 全局 UI 组件：小程序里的原生组件在这里补齐，页面代码保持原样 */
export function uiPlugin(app: App) {
  app.component('slider', UiSlider)
}