import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_SCRIPTS,
  FETCH_SCRIPTS_FULFILLED,
  FETCH_SCRIPTS_REJECTED,
} from '../../slices/scripts';

export const fetchScriptsEpic = ajaxGetEpicFactory(
  'server/getScripts',
  FETCH_SCRIPTS,
  FETCH_SCRIPTS_FULFILLED,
  FETCH_SCRIPTS_REJECTED,
);
