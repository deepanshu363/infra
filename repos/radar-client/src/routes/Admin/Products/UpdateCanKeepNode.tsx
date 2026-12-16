import capitalize from 'lodash/capitalize';
import Loading from '../../Common/Loading';
import { Form } from 'react-bootstrap';
import { UPDATE_CAN_KEEP } from '../../../redux/slices/products';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WithProductIdProps } from './types';

export const UpdateCanKeepNode = ({ productId }: WithProductIdProps) => {
  const dispatch = useDispatch();
  const product = useAppSelector(
    state => state.launchpad.allProducts.find(p => p.ProductID === productId)!,
  );
  const updating = useAppSelector(state => state.products.managingCanKeep === product.ProductID);
  if (updating) {
    return <Loading />;
  }
  return (
    <Form.Select
      aria-label="Can keep node"
      className={product.CanKeepNodeOnFailure ? 'text-success' : 'text-danger'}
      style={{ padding: '2px 5px' }}
      onChange={e => {
        dispatch(
          UPDATE_CAN_KEEP({
            ProductID: product.ProductID,
            CanKeepNodeOnFailure: e.target.value === 'Yes',
          }),
        );
      }}
      value={product.CanKeepNodeOnFailure ? 'Yes' : 'No'}
    >
      {['Yes', 'No'].map(value => (
        <option value={value} key={value}>
          {capitalize(value)}
        </option>
      ))}
    </Form.Select>
  );
};
