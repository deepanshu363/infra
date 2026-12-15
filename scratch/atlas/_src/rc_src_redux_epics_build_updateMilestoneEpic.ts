import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_MILESTONE,
  UPDATE_MILESTONE_FULFILLED,
  UPDATE_MILESTONE_REJECTED,
} from '../../slices/build';

export const UPDATE_MILESTONE_API: Api = {
  action: 'update',
  controller: 'build',
  method: 'buildmilestone',
};

export const updateMilestoneEpic = ajaxPostEpicFactory(
  UPDATE_MILESTONE_API,
  UPDATE_MILESTONE,
  UPDATE_MILESTONE_FULFILLED,
  UPDATE_MILESTONE_REJECTED,
  CANCEL,
  (_, state) => ({
    BuildRecordId: state.build.report.data.BuildRecordID,
    ...state.build.milestoneForm,
  }),
);
