import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import {
  FETCH_TEMPLATES,
  FETCH_TEMPLATES_FULFILLED,
  FETCH_TEMPLATES_REJECTED,
} from '../../slices/servers';
import { fetchTemplatesEpic } from './fetchTemplatesEpic';

ajaxGetEpicTester(
  { fetchTemplatesEpic },
  'provisioning/templates',
  FETCH_TEMPLATES,
  FETCH_TEMPLATES_FULFILLED,
  FETCH_TEMPLATES_REJECTED,
);
