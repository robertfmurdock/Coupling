const query = `
    query DashboardPairs($partyId: PartyId!) {
        party(input: {partyId: $partyId}) {
            playerList { id name imageURL }
            currentPairingSet { pairs { players { id name imageURL } } }
        }
    }`

function currentGroups({data, errors}) {
    if (errors?.length || !data?.party) throw Error('Unavailable')
    const {playerList, currentPairingSet} = data.party
    const roster = new Map(playerList.map(player => [player.id, player]))
    if (currentPairingSet === null) return []
    return currentPairingSet.pairs.map(({players}) => players.map(snapshot => {
        const {name, imageURL} = roster.get(snapshot.id) ?? snapshot
        const avatar = imageURL?.match(/^https:\/\/avatars\.githubusercontent\.com\/u\/\d+(?=\?|$)/)?.[0]
        return {name, avatar}
    }))
}

function playerCard(document, {name, avatar}) {
    const card = document.createElement('li')
    card.style.cssText = `
        flex: 1 1 4rem; min-width: 0; padding: .3rem; text-align: center;
        background: linear-gradient(#c6e2ba, darkseagreen); color: #142719;
        border: 3px outset #dab801; border-radius: .4rem;
        overflow-wrap: anywhere; font: 600 1rem/1.2 system-ui`
    const portrait = document.createElement('div')
    portrait.style.cssText = `
        width: min(100%, 4rem); aspect-ratio: 1; margin: 0 auto .3rem;
        display: grid; place-items: center; border-radius: 50%; background: #315b48;
        color: white; font-size: 1.5rem; position: relative`
    portrait.textContent = Array.from(name.trim())[0] ?? '?'
    portrait.setAttribute('aria-hidden', 'true')
    if (avatar) {
        const image = document.createElement('img')
        image.alt = ''
        image.hidden = true
        image.style.cssText = 'position:absolute; inset:0; width:100%; height:100%; border-radius:50%'
        image.referrerPolicy = 'no-referrer'
        image.onload = () => { image.hidden = false }
        image.src = avatar
        portrait.append(image)
    }
    const label = document.createElement('span')
    label.textContent = name
    card.append(portrait, label)
    return card
}

function display(container, groups) {
    const document = container.ownerDocument
    const panel = document.createElement('div')
    panel.style.cssText = 'display:flex; flex-wrap:wrap; gap:.75rem; align-items:start; justify-content:center; overflow:auto; max-height:100vh'
    for (const group of groups) {
        const list = document.createElement('ul')
        list.style.cssText = `
            display:flex; flex-wrap:wrap; gap:.2rem; list-style:none; padding:.4rem;
            margin:0; background:#223648; border-radius:.7rem; box-sizing:border-box;
            width:min(100%, ${group.length * 6.5 + 1}rem)`
        list.append(...group.map(player => playerCard(document, player)))
        panel.append(list)
    }
    container.replaceChildren(panel)
}

export function render({container, config, request}) {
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
        container.textContent = 'Pairs unavailable'
    }

    async function refresh() {
        if (Date.now() >= deadline) unavailable()
        if (pending) return
        pending = true
        const started = Date.now()
        try {
            const reply = await request(body)
            if (!active) return
            const groups = currentGroups(reply)
            const remaining = started + 60000 - Date.now()
            if (remaining <= 0) return unavailable()
            clearTimeout(expiry)
            deadline = started + 60000
            expiry = setTimeout(unavailable, remaining)
            const next = JSON.stringify(groups)
            if (next === previous) return
            if (groups.length) display(container, groups)
            else container.textContent = 'No current pairs'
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
    container.textContent = 'Loading pairs…'
    refresh()
    const poll = setInterval(refresh, 30000)
    document.addEventListener('visibilitychange', resume)
    return () => {
        active = false
        clearInterval(poll)
        clearTimeout(expiry)
        document.removeEventListener('visibilitychange', resume)
        container.replaceChildren()
    }
}
