import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  DELETE_CONFIG,
  DELETE_CONFIG_FULFILLED,
  DELETE_CONFIG_REJECTED,
} from '../../slices/signing';
import { deleteConfigEpic, DELETE_CONFIG_API } from './deleteConfigEpic';

ajaxPostEpicTester(
  { deleteConfigEpic },
  DELETE_CONFIG_API,
  DELETE_CONFIG,
  DELETE_CONFIG_FULFILLED,
  DELETE_CONFIG_REJECTED,
);
