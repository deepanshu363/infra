import { createSimpleMapTest } from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import { reloadDataEpics } from './reloadDataEpics';
import {
  FETCH_BUILD_MILESTONES,
  FETCH_BUILD_PROMOTIONS,
  FETCH_BUILD_RECORD,
  FETCH_BUILD_GRAPH,
  UPDATE_MILESTONE_FULFILLED,
  INCREASE_GRAPH_DEPTH,
  DECREASE_GRAPH_DEPTH,
} from '../../slices/build';

const [
  reloadRecordEpic,
  reloadPromotionsEpic,
  reloadMilestonesEpic,
  increaseGraphDepthEpic,
  decreaseGraphDepthEpic,
] = reloadDataEpics;

epicTester({ reloadRecordEpic }, [
  createSimpleMapTest({ UPDATE_MILESTONE_FULFILLED }, { FETCH_BUILD_RECORD }),
]);

epicTester({ reloadPromotionsEpic }, [
  createSimpleMapTest({ UPDATE_MILESTONE_FULFILLED }, { FETCH_BUILD_PROMOTIONS }),
]);

epicTester({ reloadMilestonesEpic }, [
  createSimpleMapTest({ UPDATE_MILESTONE_FULFILLED }, { FETCH_BUILD_MILESTONES }),
]);

epicTester({ increaseGraphDepthEpic }, [
  createSimpleMapTest({ INCREASE_GRAPH_DEPTH }, { FETCH_BUILD_GRAPH }),
]);

epicTester({ decreaseGraphDepthEpic }, [
  createSimpleMapTest({ DECREASE_GRAPH_DEPTH }, { FETCH_BUILD_GRAPH }),
]);
