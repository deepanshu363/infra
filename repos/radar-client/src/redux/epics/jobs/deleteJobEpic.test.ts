import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { DELETE_JOB, DELETE_JOB_FULFILLED, DELETE_JOB_REJECTED } from '../../slices/jobs';
import { deleteJobEpic, DELETE_JOB_API } from './deleteJobEpic';

ajaxPostEpicTester(
  { deleteJobEpic },
  DELETE_JOB_API,
  DELETE_JOB,
  DELETE_JOB_FULFILLED,
  DELETE_JOB_REJECTED,
);
