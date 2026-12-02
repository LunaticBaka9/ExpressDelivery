/**
 * 模块职责：应用入口，只负责调用组合根启动应用。
 * 使用方式：由 index.html 以 <script type="module" src="/src/main.js"> 加载。
 * 说明：所有装配细节集中在 app/bootstrap.js，入口保持极简。
 */

import { bootstrapApp } from './app/bootstrap.js'

bootstrapApp('#app')
