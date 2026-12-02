/**
 * 模块职责：获取布局层提供的「滚动到顶部」能力（依赖注入消费端）。
 *
 * 使用方式：
 *   const scrollToTop = useLayoutScroll()
 *   watch(activeTab, () => scrollToTop())   // 切换页签后回到顶部
 *
 * 说明：滚动容器属于布局层（AppLayout）的职责，页面不应直接查询 DOM 选择器；
 *      未注入时返回空函数，保证组件可独立渲染（例如单元测试）。
 */

import { inject } from 'vue'
import { LAYOUT_SCROLL_KEY } from '../app/provide-keys.js'

export function useLayoutScroll() {
  return inject(LAYOUT_SCROLL_KEY, () => {})
}
