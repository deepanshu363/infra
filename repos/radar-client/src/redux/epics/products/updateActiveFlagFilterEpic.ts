import { mapActionsWithSamePayloads } from '../../helpers/mapEpicFactory';
import { UPDATE_ACTIVE_FLAG, UPDATE_ACTIVE_FLAG_PENDING } from '../../slices/products';

export const updateActiveFlagFilterEpic = mapActionsWithSamePayloads(
  UPDATE_ACTIVE_FLAG,
  UPDATE_ACTIVE_FLAG_PENDING,
  (_, state) => !state.products.managingActiveFlag,
);
