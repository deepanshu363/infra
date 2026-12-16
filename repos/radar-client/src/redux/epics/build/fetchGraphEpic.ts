import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_GRAPH,
  FETCH_BUILD_GRAPH_FULFILLED,
  FETCH_BUILD_GRAPH_REJECTED,
} from '../../slices/build';

type GraphRequestData = {
  id: number;
  depth: number;
};

export const fetchGraphEpic = ajaxGetEpicFactory(
  (payload: GraphRequestData) =>
    `bom/BuildDependencyGraph?buildRecordId=${payload.id}&depth=${payload.depth}`,
  FETCH_BUILD_GRAPH,
  FETCH_BUILD_GRAPH_FULFILLED,
  FETCH_BUILD_GRAPH_REJECTED,
  CANCEL,
  (_, state) => ({
    id: state.build.report.data.BuildRecordID,
    depth: state.build.graph.depth,
  }),
);
