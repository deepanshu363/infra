import { mapActionsWithDifferentPayloads } from '../../helpers/mapEpicFactory';
import {
  CREATE_JOB_FULFILLED,
  FETCH_JOBS_BY_PRODUCT,
  UPDATE_JOB_FULFILLED,
} from '../../slices/jobs';

export const reloadEpics = [
  mapActionsWithDifferentPayloads(
    CREATE_JOB_FULFILLED,
    FETCH_JOBS_BY_PRODUCT,
    (_, state) => state.product.id,
  ),
  mapActionsWithDifferentPayloads(
    UPDATE_JOB_FULFILLED,
    FETCH_JOBS_BY_PRODUCT,
    (_, state) => state.product.id,
  ),
];
