import {createRoot} from 'react-dom/client'
import {flushSync} from 'react-dom'
import {currentPairsCards, pairsUnavailable} from './Coupling-client/com/zegreatrob/coupling/client/CurrentPairsWidget.export.mjs'
import rob from './images/players/rob.png?inline'
import autumn from './images/players/autumn.png?inline'
import animations from './com/zegreatrob/coupling/client/animations.css?inline'
import styles from './current-pairs.css?inline'

const query = `
    query DashboardPairs($partyId: PartyId!) {
        party(input: {partyId: $partyId}) {
            playerList { id name imageURL }
            currentPairingSet { pairs { players { id name imageURL } } }
        }
    }`

export function render({container, config, request}) {
    const style = container.ownerDocument.createElement('style')
    style.textContent = config.prereleaseMode ? animations + styles : styles
    container.ownerDocument.head.append(style)
    const root = createRoot(container)
    const show = content => flushSync(() => root.render(content))
    const body = JSON.stringify({query, variables: {partyId: config.resource}})
    let active = true
    let pending = false
    let previous
    let expiry
    let deadline = Infinity

    function unavailable() {
        clearTimeout(expiry)
        deadline = Infinity
        previous = undefined
        show(config.prereleaseMode ? pairsUnavailable(rob, autumn) : 'Pairs unavailable')
    }

    async function refresh() {
        if (Date.now() >= deadline) unavailable()
        if (pending) return
        pending = true
        const started = Date.now()
        try {
            const reply = await request(body)
            if (!active) return
            if (reply.errors?.length || !reply.data?.party) return unavailable()
            const party = reply.data.party
            const remaining = started + 60000 - Date.now()
            if (remaining <= 0) return unavailable()
            clearTimeout(expiry)
            deadline = started + 60000
            expiry = setTimeout(unavailable, remaining)
            const next = JSON.stringify(party)
            if (next === previous) return
            show(currentPairsCards(party))
            previous = next
        } catch {
            if (active) unavailable()
        } finally {
            pending = false
        }
    }

    const document = container.ownerDocument
    function resume() {
        if (!document.hidden) refresh()
    }
    show('Loading pairs…')
    refresh()
    const poll = setInterval(refresh, 30000)
    document.addEventListener('visibilitychange', resume)
    return () => {
        active = false
        clearInterval(poll)
        clearTimeout(expiry)
        document.removeEventListener('visibilitychange', resume)
        root.unmount()
        style.remove()
    }
}
