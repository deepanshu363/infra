import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BUILD_MILESTONES,
  FETCH_BUILD_MILESTONES_FULFILLED,
  FETCH_BUILD_MILESTONES_REJECTED,
} from '../../slices/build';

export const fetchMilestonesEpic = ajaxGetEpicFactory(
  (payload: number) => `Build/BuildMilestoneProgressions?BuildRecordId=${payload}`,
  FETCH_BUILD_MILESTONES,
  FETCH_BUILD_MILESTONES_FULFILLED,
  FETCH_BUILD_MILESTONES_REJECTED,
  CANCEL,
  (_, state) => state.build.report.data.BuildRecordID,
);
