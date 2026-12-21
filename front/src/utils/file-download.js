/**
 * 模块职责：浏览器文件下载辅助工具（将 Blob 触发为本地文件保存）。
 */

/**
 * 触发浏览器下载 Blob 文件。
 * @param {Blob} blob 文件二进制数据
 * @param {string} filename 保存文件名
 */
export function triggerBlobDownload(blob, filename = 'export.xlsx') {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  document.body.appendChild(anchor)
  anchor.click()
  document.body.removeChild(anchor)
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
