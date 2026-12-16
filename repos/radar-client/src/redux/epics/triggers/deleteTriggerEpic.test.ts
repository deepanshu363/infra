import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import {
  DELETE_TRIGGER,
  DELETE_TRIGGER_FULFILLED,
  DELETE_TRIGGER_REJECTED,
} from '../../slices/triggers';
import { deleteTriggerEpic, DELETE_TRIGGER_API } from './deleteTriggerEpic';

ajaxPostEpicTester(
  { deleteTriggerEpic },
  DELETE_TRIGGER_API,
  DELETE_TRIGGER,
  DELETE_TRIGGER_FULFILLED,
  DELETE_TRIGGER_REJECTED,
);
