import { mapActionsWithoutPayloads } from '../../helpers/mapEpicFactory';
import {
  DECREASE_GRAPH_DEPTH,
  FETCH_BUILD_GRAPH,
  FETCH_BUILD_MILESTONES,
  FETCH_BUILD_PROMOTIONS,
  FETCH_BUILD_RECORD,
  INCREASE_GRAPH_DEPTH,
  UPDATE_MILESTONE_FULFILLED,
} from '../../slices/build';

export const reloadDataEpics = [
  mapActionsWithoutPayloads(UPDATE_MILESTONE_FULFILLED, FETCH_BUILD_RECORD),
  mapActionsWithoutPayloads(UPDATE_MILESTONE_FULFILLED, FETCH_BUILD_PROMOTIONS),
  mapActionsWithoutPayloads(UPDATE_MILESTONE_FULFILLED, FETCH_BUILD_MILESTONES),
  mapActionsWithoutPayloads(INCREASE_GRAPH_DEPTH, FETCH_BUILD_GRAPH),
  mapActionsWithoutPayloads(DECREASE_GRAPH_DEPTH, FETCH_BUILD_GRAPH),
];
