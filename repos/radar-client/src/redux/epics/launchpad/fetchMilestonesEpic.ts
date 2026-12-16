import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_MILESTONES,
  FETCH_MILESTONES_FULFILLED,
  FETCH_MILESTONES_REJECTED,
} from '../../slices/launchpad';

export const fetchMilestonesEpic = ajaxGetEpicFactory(
  (payload: number) => `build/BuildMilestone?minPromotionState=${payload}`,
  FETCH_MILESTONES,
  FETCH_MILESTONES_FULFILLED,
  FETCH_MILESTONES_REJECTED,
);
