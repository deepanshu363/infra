import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  DELETE_SERVICE,
  DELETE_SERVICE_FULFILLED,
  DELETE_SERVICE_REJECTED,
} from '../../slices/signing';
import { deleteServiceEpic, DELETE_SERVICE_API } from './deleteServiceEpic';

ajaxPostEpicTester(
  { deleteServiceEpic },
  DELETE_SERVICE_API,
  DELETE_SERVICE,
  DELETE_SERVICE_FULFILLED,
  DELETE_SERVICE_REJECTED,
);
