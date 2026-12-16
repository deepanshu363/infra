import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import { CREATE_JOB, CREATE_JOB_FULFILLED, CREATE_JOB_REJECTED } from '../../slices/jobs';
import { createJobEpic, CREATE_JOB_API } from './createJobEpic';

ajaxPostEpicTester(
  { createJobEpic },
  CREATE_JOB_API,
  CREATE_JOB,
  CREATE_JOB_FULFILLED,
  CREATE_JOB_REJECTED,
  CANCEL,
  [
    {
      state: { jobs: { job: { id: 123 } } },
      mapped: { id: 123 },
    },
  ],
);
