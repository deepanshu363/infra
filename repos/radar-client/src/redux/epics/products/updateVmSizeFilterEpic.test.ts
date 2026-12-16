import { epicTester } from '../../../test/epicTester';
import { UPDATE_VM_SIZE, UPDATE_VM_SIZE_PENDING } from '../../slices/products';
import { updateVmSizeFilterEpic } from './updateVmSizeFilterEpic';

const payload = {
  ProductID: 1,
  ProductLongName: 'DUMMY',
  MaxVMSize: 'large' as const,
};

epicTester({ updateVmSizeFilterEpic }, [
  {
    name: 'map pending',
    state: { products: {} },
    hot: ['a', { a: UPDATE_VM_SIZE(payload) }],
    output: ['a', { a: UPDATE_VM_SIZE_PENDING(payload) }],
  },
  {
    name: 'skip when busy',
    state: { products: { managingVmSize: 123 } },
    hot: ['a', { a: UPDATE_VM_SIZE(payload) }],
    output: [''],
  },
]);
