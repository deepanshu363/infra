import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CREATE_JOB, CREATE_JOB_FULFILLED, CREATE_JOB_REJECTED } from '../../slices/jobs';

export const CREATE_JOB_API: Api = {
  action: 'create',
  controller: 'buildsystemjob',
  method: 'create',
};

export const createJobEpic = ajaxPostEpicFactory(
  CREATE_JOB_API,
  CREATE_JOB,
  CREATE_JOB_FULFILLED,
  CREATE_JOB_REJECTED,
  CANCEL,
  (_, state) => state.jobs.job,
);
