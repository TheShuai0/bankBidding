/**
 * 本地/公网预览服务器（等价于生产 nginx 的几条规则，无需安装 nginx）
 *
 *   GET /                      → 302 跳转 /bankBidding/
 *   /bankBidding/api/**        → 反向代理到后端 http://127.0.0.1:8091（保留 context-path）
 *   /bankBidding/**            → 静态文件（bankBidding/dist），找不到时回退 index.html（SPA）
 *
 * 用法：node tools/preview-server.cjs [--port 80] [--api 8091]
 */
const http = require('http')
const fs = require('fs')
const path = require('path')

const args = process.argv.slice(2)
const argOf = (name, def) => {
  const i = args.indexOf(name)
  return i >= 0 && args[i + 1] ? args[i + 1] : def
}
const PORT = Number(argOf('--port', process.env.PORT || 80))
const API_PORT = Number(argOf('--api', process.env.API_PORT || 8091))
const API_HOST = process.env.API_HOST || '127.0.0.1'
const BASE = '/bankBidding/'
const DIST = path.join(__dirname, '..', 'bankBidding', 'dist')

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.svg': 'image/svg+xml',
  '.ico': 'image/x-icon',
  '.woff': 'font/woff',
  '.woff2': 'font/woff2',
  '.ttf': 'font/ttf',
  '.map': 'application/json; charset=utf-8',
}

function proxyApi(req, res) {
  const opts = {
    host: API_HOST,
    port: API_PORT,
    method: req.method,
    path: req.url, // 已经带 /bankBidding 前缀
    headers: { ...req.headers, host: `${API_HOST}:${API_PORT}` },
  }
  const upstream = http.request(opts, (up) => {
    res.writeHead(up.statusCode || 502, up.headers)
    up.pipe(res)
  })
  upstream.on('error', (e) => {
    res.writeHead(502, { 'Content-Type': 'application/json; charset=utf-8' })
    res.end(JSON.stringify({ code: 50000, message: '后端不可用: ' + e.message, data: null }))
  })
  req.pipe(upstream)
}

function sendFile(res, file) {
  fs.stat(file, (err, st) => {
    if (err || !st.isFile()) {
      // SPA 回退
      const index = path.join(DIST, 'index.html')
      fs.readFile(index, (e2, buf) => {
        if (e2) {
          res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' })
          return res.end('not found')
        }
        res.writeHead(200, { 'Content-Type': MIME['.html'], 'Cache-Control': 'no-cache' })
        res.end(buf)
      })
      return
    }
    const ext = path.extname(file).toLowerCase()
    const hashed = /-[A-Za-z0-9_-]{8,}\.(js|css)$/.test(file)
    res.writeHead(200, {
      'Content-Type': MIME[ext] || 'application/octet-stream',
      'Content-Length': st.size,
      'Cache-Control': hashed ? 'public, max-age=14400' : ext === '.html' ? 'no-cache' : 'public, max-age=3600',
    })
    fs.createReadStream(file).pipe(res)
  })
}

const server = http.createServer((req, res) => {
  const url = req.url.split('?')[0]

  // 根路径 → 跳转到前端前缀，保证旧二维码/旧链接也能打开
  if (url === '/' || url === '/index.html') {
    res.writeHead(302, { Location: BASE })
    return res.end()
  }

  if (url.startsWith('/bankBidding/api/')) {
    return proxyApi(req, res)
  }

  if (url.startsWith('/bankBidding/')) {
    let rel = decodeURIComponent(url.slice(BASE.length))
    if (!rel || rel.endsWith('/')) rel += 'index.html'
    const file = path.join(DIST, rel)
    if (!file.startsWith(DIST)) {
      res.writeHead(403)
      return res.end()
    }
    return sendFile(res, file)
  }

  res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' })
  res.end('not found')
})

server.listen(PORT, '0.0.0.0', () => {
  console.log(`[preview] http://0.0.0.0:${PORT}${BASE}  →  dist=${DIST}`)
  console.log(`[preview] /bankBidding/api/** → http://${API_HOST}:${API_PORT}`)
})