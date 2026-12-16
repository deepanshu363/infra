import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import { UPDATE_JOB, UPDATE_JOB_FULFILLED, UPDATE_JOB_REJECTED } from '../../slices/jobs';
import { updateJobEpic, UPDATE_JOB_API } from './updateJobEpic';

ajaxPostEpicTester(
  { updateJobEpic },
  UPDATE_JOB_API,
  UPDATE_JOB,
  UPDATE_JOB_FULFILLED,
  UPDATE_JOB_REJECTED,
  CANCEL,
  [
    {
      state: { jobs: { job: { id: 123 } } },
      mapped: { id: 123 },
    },
  ],
);
