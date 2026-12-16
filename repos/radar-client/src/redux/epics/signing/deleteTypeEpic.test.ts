import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { DELETE_TYPE, DELETE_TYPE_FULFILLED, DELETE_TYPE_REJECTED } from '../../slices/signing';
import { deleteTypeEpic, DELETE_TYPE_API } from './deleteTypeEpic';

ajaxPostEpicTester(
  { deleteTypeEpic },
  DELETE_TYPE_API,
  DELETE_TYPE,
  DELETE_TYPE_FULFILLED,
  DELETE_TYPE_REJECTED,
);
