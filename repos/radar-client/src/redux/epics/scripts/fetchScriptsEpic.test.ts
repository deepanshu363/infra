import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_SCRIPTS,
  FETCH_SCRIPTS_FULFILLED,
  FETCH_SCRIPTS_REJECTED,
} from '../../slices/scripts';
import { fetchScriptsEpic } from './fetchScriptsEpic';

ajaxGetEpicTester(
  { fetchScriptsEpic },
  'server/getScripts',
  FETCH_SCRIPTS,
  FETCH_SCRIPTS_FULFILLED,
  FETCH_SCRIPTS_REJECTED,
);
