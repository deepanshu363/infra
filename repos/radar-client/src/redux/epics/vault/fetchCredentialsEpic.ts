import { CANCEL } from '../../actions/cancel';
import { ajaxGetEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  FETCH_CREDENTIALS,
  FETCH_CREDENTIALS_FULFILLED,
  FETCH_CREDENTIALS_REJECTED,
} from '../../slices/vault';

export const fetchCredentialsEpic = ajaxGetEpicFactory(
  (productId: number) => `Credential/All?productId=${productId}`,
  FETCH_CREDENTIALS,
  FETCH_CREDENTIALS_FULFILLED,
  FETCH_CREDENTIALS_REJECTED,
  CANCEL,
  (_, state) => state.product.id,
);
