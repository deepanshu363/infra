import { OPEN_DEPENDENCY_GRAPH_URL, OPEN_URL } from '../../actions/url';
import { mapActionsWithDifferentPayloads } from '../../helpers/mapEpicFactory';

/**
 * Resolve the id of a node from the dependecy graph
 * to a url and dispatch OPEN_URL with that value.
 */
export const openDependencyGraphUrlEpic = mapActionsWithDifferentPayloads(
  OPEN_DEPENDENCY_GRAPH_URL,
  OPEN_URL,
  (id, state) => state.build.graph.data.urls[id],
);
