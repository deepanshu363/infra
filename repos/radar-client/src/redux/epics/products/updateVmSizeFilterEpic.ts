import { mapActionsWithSamePayloads } from '../../helpers/mapEpicFactory';
import { UPDATE_VM_SIZE, UPDATE_VM_SIZE_PENDING } from '../../slices/products';

export const updateVmSizeFilterEpic = mapActionsWithSamePayloads(
  UPDATE_VM_SIZE,
  UPDATE_VM_SIZE_PENDING,
  (_, state) => !state.products.managingVmSize,
);
