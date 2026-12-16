import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { RETAIN, RETAIN_FULFILLED, RETAIN_REJECTED } from '../../slices/build';

export const RETAIN_PERMANENTLY_API: Api = {
  action: 'retain',
  controller: 'build',
  method: 'retainbuildpermanently',
};

export const retainEpic = ajaxPostEpicFactory(
  RETAIN_PERMANENTLY_API,
  RETAIN,
  RETAIN_FULFILLED,
  RETAIN_REJECTED,
  CANCEL,
  (_, state) => ({ BuildRecordId: state.build.report.data.BuildRecordID }),
);
