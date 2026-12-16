import { epicTester } from '../../../test/epicTester';
import { UPDATE_ACTIVE_FLAG, UPDATE_ACTIVE_FLAG_PENDING } from '../../slices/products';
import { updateActiveFlagFilterEpic } from './updateActiveFlagFilterEpic';

const payload = {
  ProductID: 1,
  Active: true,
};

epicTester({ updateActiveFlagFilterEpic }, [
  {
    name: 'map pending',
    state: { products: {} },
    hot: ['a', { a: UPDATE_ACTIVE_FLAG(payload) }],
    output: ['a', { a: UPDATE_ACTIVE_FLAG_PENDING(payload) }],
  },
  {
    name: 'skip when busy',
    state: { products: { managingActiveFlag: 123 } },
    hot: ['a', { a: UPDATE_ACTIVE_FLAG(payload) }],
    output: [''],
  },
]);
