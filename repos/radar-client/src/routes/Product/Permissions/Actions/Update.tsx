import { arrayEqualByProp } from '../../../../utilities/comparators';
import { Form } from 'react-bootstrap';
import { ProductUser } from '../../../../redux/slices/permissions/types';
import { UPDATE_PRODUCT_USER } from '../../../../redux/slices/permissions';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

type UpdateProps = {
  user: ProductUser;
};

export const Update = ({ user }: UpdateProps) => {
  const dispatch = useDispatch();
  const productId = useAppSelector(state => state.product.id);
  const groups = useAppSelector(
    state => state.permissions.groups.ProductGroups,
    arrayEqualByProp('id'),
  );
  return (
    <Form.Select
      style={{ margin: -5, maxWidth: 300, paddingTop: 3, paddingBottom: 3 }}
      onChange={e =>
        dispatch(
          UPDATE_PRODUCT_USER({
            groupId: Number((e.target as HTMLSelectElement).value),
            productId,
            userId: user.id,
          }),
        )
      }
      value={user.group.id}
    >
      {groups.map(option => (
        <option value={option.id} key={option.id}>
          {option.name}
        </option>
      ))}
    </Form.Select>
  );
};
