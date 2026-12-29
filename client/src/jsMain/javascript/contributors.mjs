import {mountContributors} from './Coupling-client/com/zegreatrob/coupling/client/ContributorsWidget.export.mjs'
import styles from './contributors.css?inline'

const moduleUrl = import.meta.url
const overlay = new URL('overlay.png', moduleUrl).href

export function render({container, config, data, request, watch}) {
    return mountContributors(container, config.resource, data, request, watch, overlay, styles)
}
