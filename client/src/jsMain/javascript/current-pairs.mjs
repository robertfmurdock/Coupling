import {mountCurrentPairs} from './Coupling-client/com/zegreatrob/coupling/client/CurrentPairsWidget.export.mjs'
import overlay from './images/overlay.png?no-inline'
import rob from './images/players/rob.png'
import autumn from './images/players/autumn.png'
import styles from './current-pairs.css?inline'

export function render({container, config, request}) {
    return mountCurrentPairs(container, config.resource, request, {rob, autumn, overlay, styles})
}
