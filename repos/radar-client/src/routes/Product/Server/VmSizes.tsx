import capitalize from 'lodash/capitalize';
import { arrayEqualByProp } from '../../../utilities/comparators';
import { Form } from 'react-bootstrap';
import { Product, VmSize } from '../../../redux/slices/launchpad/types';
import { RootState } from '../../../redux/store';
import { Server } from '../../../redux/slices/servers/types';
import { SET_VM_SIZE } from '../../../redux/slices/servers';
import { shallowEqual, useDispatch } from 'react-redux';
import { useAppSelector } from '../../../hooks/useSelector';
import { VM_SIZES } from '../../../redux/slices/servers/constants';

type VmSizesProps = {
  selector: (state: RootState) => Server[];
};

/**
 * Finds the lowest value of `MaxVMSize` for a list of servers.
 * The `MaxVMSize` size information is in the list of products,
 * so the servers are mapped to sizes via the list of products
 * before selecting the minimum value.
 *
 * @param servers A list of servers
 * @param products A list of products
 * @returns The lowest value for `MaxVMSize` for a list of servers
 */
const getMaxVmSize = (servers: Server[], products: Product[]) => {
  const sizes = servers.map(
    server =>
      products.find(product => product.ProductID === server.ProductId)?.MaxVMSize || 'large',
  );
  const indices = sizes.map(size => VM_SIZES.indexOf(size)).filter(index => index >= 0);
  return Math.min(...indices);
};

/**
 * Displays the form control for selecting a VM size for one or more servers.
 * Any sizes that are larger than the product's maximum allowed size are disabled.
 *
 * @param props The component props
 * @param props.selector Redux selector for getting the list of selected servers
 */
export const VmSizes = ({ selector }: VmSizesProps) => {
  const dispatch = useDispatch();
  const servers = useAppSelector(selector, arrayEqualByProp('ProductId'));
  const products = useAppSelector(state => state.launchpad.products, shallowEqual);
  const value = useAppSelector(state => state.servers.server.VMSize);
  const max = getMaxVmSize(servers, products);
  return (
    <Form.Group style={{ margin: 0 }}>
      {VM_SIZES.map((size, index) => (
        <Form.Check
          type="radio"
          id={size}
          key={size}
          value={size}
          label={capitalize(size)}
          disabled={index > max}
          checked={size === value}
          onChange={e => dispatch(SET_VM_SIZE((e.target as HTMLInputElement).value as VmSize))}
          style={{ margin: 7 }}
          required
          inline
        />
      ))}
    </Form.Group>
  );
};
