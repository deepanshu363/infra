import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_PARAMETERS,
  FETCH_PARAMETERS_FULFILLED,
  FETCH_PARAMETERS_REJECTED,
} from '../../slices/jobs';

export const fetchParametersEpic = ajaxGetEpicFactory(
  (payload: { id: number; branch?: string }) => {
    let url = `JobTriggerConfig/GetJobParameters?id=${payload.id}`;
    if (payload.branch) {
      url += `&branch=${encodeURIComponent(payload.branch)}`;
    }
    return url;
  },
  FETCH_PARAMETERS,
  FETCH_PARAMETERS_FULFILLED,
  FETCH_PARAMETERS_REJECTED,
  CANCEL,
  (payload, state) => {
    if (payload === 'FROM_WEBHOOK') {
      return state.webhook;
    } else if (payload === 'FROM_BUILD_NOW') {
      return state.buildNow;
    } else if (payload === 'FROM_TRIGGER') {
      return {
        id: state.triggers.trigger.TargetJobId,
        branch: state.triggers.trigger.TargetBranch,
      };
    } else {
      throw new Error('Invalid data source while fetching job parameters');
    }
  },
  response => response.parameters,
);
