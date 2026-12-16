import { ADD_PRODUCT_USERS } from '../../../../redux/slices/permissions';
import { Button } from 'react-bootstrap';
import { MdAdd } from 'react-icons/md';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

type AddProps = {
  id: number;
};

export const Add = ({ id }: AddProps) => {
  const dispatch = useDispatch();
  const productId = useAppSelector(state => state.product.id);
  return (
    <Button
      aria-label="add"
      variant="primary"
      style={{ margin: -5 }}
      size="sm"
      onClick={() =>
        dispatch(
          ADD_PRODUCT_USERS({
            productId,
            groupId: 2,
            userIds: [id],
          }),
        )
      }
    >
      <MdAdd />
    </Button>
  );
};
