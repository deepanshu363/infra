import { mapActionsWithSamePayloads } from '../../helpers/mapEpicFactory';
import { UPDATE_CAN_KEEP, UPDATE_CAN_KEEP_PENDING } from '../../slices/products';

export const updateCanKeepFilterEpic = mapActionsWithSamePayloads(
  UPDATE_CAN_KEEP,
  UPDATE_CAN_KEEP_PENDING,
  (_, state) => !state.products.managingCanKeep,
);
