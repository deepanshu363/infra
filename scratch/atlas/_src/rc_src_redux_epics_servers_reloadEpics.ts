import { AnyEpic } from '../../helpers/types';
import { mapActionsWithDifferentPayloads } from '../../helpers/mapEpicFactory';
import {
  DESTROY_SERVER_FULFILLED,
  FETCH_SERVER_BY_PRODUCT,
  PROVISION_SERVER_FULFILLED,
  REBOOT_SERVER_FULFILLED,
  RECONFIGURE_SERVER_FULFILLED,
} from '../../slices/servers';
import { RootState } from '../../store';

const productId = (_: undefined, state: RootState) => state.product.id;
const when = (_: undefined, state: RootState) => !!state.product.id;

export const reloadEpics: AnyEpic[] = [
  mapActionsWithDifferentPayloads(
    DESTROY_SERVER_FULFILLED,
    FETCH_SERVER_BY_PRODUCT,
    productId,
    when,
  ),
  mapActionsWithDifferentPayloads(
    PROVISION_SERVER_FULFILLED,
    FETCH_SERVER_BY_PRODUCT,
    productId,
    when,
  ),
  mapActionsWithDifferentPayloads(
    REBOOT_SERVER_FULFILLED,
    FETCH_SERVER_BY_PRODUCT,
    productId,
    when,
  ),
  mapActionsWithDifferentPayloads(
    RECONFIGURE_SERVER_FULFILLED,
    FETCH_SERVER_BY_PRODUCT,
    productId,
    when,
  ),
];
