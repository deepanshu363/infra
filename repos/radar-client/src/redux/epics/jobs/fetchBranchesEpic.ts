import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_BRANCHES,
  FETCH_BRANCHES_FULFILLED,
  FETCH_BRANCHES_REJECTED,
} from '../../slices/jobs';

export const fetchBranchesEpic = ajaxGetEpicFactory(
  (payload: number) => `JobTriggerConfig/GetJobBranches?id=${payload}`,
  FETCH_BRANCHES,
  FETCH_BRANCHES_FULFILLED,
  FETCH_BRANCHES_REJECTED,
  CANCEL,
  (payload, state) => {
    if (payload === 'FROM_WEBHOOK') {
      return state.webhook.id;
    } else if (payload === 'FROM_BUILD_NOW') {
      return state.buildNow.id;
    } else if (payload === 'FROM_TRIGGER') {
      return state.triggers.trigger.TargetJobId;
    } else {
      throw new Error('Invalid data source while fetching job branches');
    }
  },
);
