import capitalize from 'lodash/capitalize';
import Loading from '../../Common/Loading';
import { Form } from 'react-bootstrap';
import { UPDATE_VM_SIZE } from '../../../redux/slices/products';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { VM_SIZES, VM_SIZE_STYLES } from '../../../redux/slices/servers/constants';
import { WithProductIdProps } from './types';

export const UpdateProductSize = ({ productId }: WithProductIdProps) => {
  const dispatch = useDispatch();
  const product = useAppSelector(
    state => state.launchpad.allProducts.find(p => p.ProductID === productId)!,
  );
  const updating = useAppSelector(state => state.products.managingVmSize === product.ProductID);
  if (updating) {
    return <Loading />;
  }
  return (
    <Form.Select
      aria-label="Max VM size"
      className={'text-' + VM_SIZE_STYLES[product.MaxVMSize]}
      style={{ padding: '2px 5px' }}
      onChange={e => {
        dispatch(
          UPDATE_VM_SIZE({
            ProductID: product.ProductID,
            MaxVMSize: e.target.value as (typeof VM_SIZES)[number],
          }),
        );
      }}
      value={product.MaxVMSize}
    >
      {VM_SIZES.map(size => (
        <option value={size} key={size}>
          {capitalize(size)}
        </option>
      ))}
    </Form.Select>
  );
};
