import {render} from 'current-pairs'

const {port1: port, port2} = new MessageChannel()
let id = 0

// The renderer keeps at most one request outstanding.
function request(body) {
    return new Promise((resolve, reject) => {
        port.onmessage = ({data}) => {
            if (data.reply !== id) return
            if (data.failed) reject(new Error('Request failed'))
            else resolve(data.result)
        }
        port.postMessage({type: 'request', id: ++id, body})
    })
}

port.onmessage = ({data: {resource}}) => {
    const container = document.querySelector('main')
    port.postMessage('ready')
    const cleanup = render({container, config: {resource, prereleaseMode: container.hasAttribute('data-prerelease')}, request})
    window.addEventListener('pagehide', () => {
        port.close()
        cleanup()
    }, {once: true})
}
if (parent !== window) parent.postMessage('widget-page-v1', 'https://dashboard.zegreatrob.com', [port2])
