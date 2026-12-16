import { Button } from 'react-bootstrap';
import { MdDelete } from 'react-icons/md';
import { REMOVE_PRODUCT_USER } from '../../../../redux/slices/permissions';
import { useAppSelector } from '../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

type DeleteProps = {
  id: number;
};

export const Delete = ({ id }: DeleteProps) => {
  const dispatch = useDispatch();
  const productId = useAppSelector(state => state.product.id);
  return (
    <Button
      aria-label="delete"
      variant="danger"
      size="sm"
      style={{ margin: -5 }}
      onClick={() =>
        dispatch(
          REMOVE_PRODUCT_USER({
            productId,
            userIds: [id],
          }),
        )
      }
    >
      <MdDelete />
    </Button>
  );
};
