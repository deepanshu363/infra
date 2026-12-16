import { epicTester } from '../../../test/epicTester';
import { UPDATE_CAN_KEEP, UPDATE_CAN_KEEP_PENDING } from '../../slices/products';
import { updateCanKeepFilterEpic } from './updateCanKeepFilterEpic';

const payload = {
  ProductID: 1,
  CanKeepNodeOnFailure: true,
};

epicTester({ updateCanKeepFilterEpic }, [
  {
    name: 'map pending',
    state: { products: {} },
    hot: ['a', { a: UPDATE_CAN_KEEP(payload) }],
    output: ['a', { a: UPDATE_CAN_KEEP_PENDING(payload) }],
  },
  {
    name: 'skip when busy',
    state: { products: { managingCanKeep: 123 } },
    hot: ['a', { a: UPDATE_CAN_KEEP(payload) }],
    output: [''],
  },
]);
