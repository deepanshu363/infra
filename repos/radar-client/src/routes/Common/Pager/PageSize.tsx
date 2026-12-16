import { AnyAction } from '@reduxjs/toolkit';
import { Form } from 'react-bootstrap';
import { RootState } from '../../../redux/store';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

type PageSizeProps = {
  action: (payload: number) => AnyAction;
  size: (state: RootState) => number;
};

export const PageSize = ({ action, size }: PageSizeProps) => {
  const dispatch = useDispatch();
  const _size = useAppSelector(size);
  return (
    <Form.Select
      style={{ margin: '0 15px 0', float: 'right', width: 'unset' }}
      value={_size}
      onChange={e => dispatch(action(Number((e.target as HTMLSelectElement).value)))}
    >
      {[10, 15, 20, 25, 50, 100].map(n => (
        <option value={n} key={n}>
          {n} rows per page
        </option>
      ))}
    </Form.Select>
  );
};
