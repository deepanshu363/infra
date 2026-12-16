import Loading from '../../Common/Loading';
import { Form } from 'react-bootstrap';
import { UPDATE_ACTIVE_FLAG } from '../../../redux/slices/products'; //
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WithProductIdProps } from './types';

export const UpdateActiveFlag = ({ productId }: WithProductIdProps) => {
  const dispatch = useDispatch();
  const product = useAppSelector(
    state => state.launchpad.allProducts.find(p => p.ProductID === productId)!,
  );
  const updating = useAppSelector(state => state.products.managingActiveFlag === product.ProductID);
  if (updating) {
    return <Loading />;
  }
  return (
    <Form.Select
      aria-label="Active Flag"
      className={product.Active ? 'text-success' : 'text-danger'}
      style={{ padding: '2px 5px' }}
      onChange={e => {
        dispatch(
          UPDATE_ACTIVE_FLAG({
            ProductID: product.ProductID,
            Active: e.target.value === 'Yes',
          }),
        );
      }}
      value={product.Active ? 'Yes' : 'No'}
    >
      {['Yes', 'No'].map(value => (
        <option value={value} key={value}>
          {value}
        </option>
      ))}
    </Form.Select>
  );
};
