import { mapActionsWithoutPayloads } from '../../helpers/mapEpicFactory';
import { FETCH_LOGS_FULFILLED, SET_SCROLL_OFFSET } from '../../slices/logs';

/**
 * This epic updates the scroll offset of the build logs
 * after the request to load more logs is fulfilled,
 * but only if the logs are already scrolled to the bottom.
 * This offset is then picked up by the `AutoScroller`
 * component to keep the logs scrolled to the bottom.
 */
export const autoScrollEpic = mapActionsWithoutPayloads(
  FETCH_LOGS_FULFILLED,
  SET_SCROLL_OFFSET,
  (_, state) => state.logs.scroll.bottom && state.logs.scroll.offset !== state.logs.lines.length,
);
