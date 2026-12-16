import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_MILESTONES,
  FETCH_MILESTONES_FULFILLED,
  FETCH_MILESTONES_REJECTED,
} from '../../slices/launchpad';
import { fetchMilestonesEpic } from './fetchMilestonesEpic';

ajaxGetEpicTester(
  { fetchMilestonesEpic },
  [{ payload: 123, url: 'build/BuildMilestone?minPromotionState=123' }],
  FETCH_MILESTONES,
  FETCH_MILESTONES_FULFILLED,
  FETCH_MILESTONES_REJECTED,
);
