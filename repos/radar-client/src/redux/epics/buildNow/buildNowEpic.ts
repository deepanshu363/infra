import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { BUILD_NOW, BUILD_NOW_FULFILLED, BUILD_NOW_REJECTED } from '../../slices/buildNow';
import { CANCEL } from '../../actions/cancel';

export const buildNowEpic = ajaxPostEpicFactory(
  'BuildSystemJob/trigger',
  BUILD_NOW,
  BUILD_NOW_FULFILLED,
  BUILD_NOW_REJECTED,
  CANCEL,
  (_, state) => ({
    Id: state.buildNow.id,
    Branch: state.buildNow.branch,
    Parameters: state.buildNow.parameters,
  }),
  response => response.JobUrl,
);
