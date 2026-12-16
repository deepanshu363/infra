import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { UPDATE_JOB, UPDATE_JOB_FULFILLED, UPDATE_JOB_REJECTED } from '../../slices/jobs';

export const UPDATE_JOB_API: Api = {
  action: 'update',
  controller: 'buildsystemjob',
  method: 'update',
};

export const updateJobEpic = ajaxPostEpicFactory(
  UPDATE_JOB_API,
  UPDATE_JOB,
  UPDATE_JOB_FULFILLED,
  UPDATE_JOB_REJECTED,
  CANCEL,
  (_, state) => state.jobs.job,
);
