import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_TEMPLATES,
  FETCH_TEMPLATES_FULFILLED,
  FETCH_TEMPLATES_REJECTED,
} from '../../slices/servers';

export const fetchTemplatesEpic = ajaxGetEpicFactory(
  'provisioning/templates',
  FETCH_TEMPLATES,
  FETCH_TEMPLATES_FULFILLED,
  FETCH_TEMPLATES_REJECTED,
);
