import { Message } from '../../Common/Message';
import { SET_FILTER } from '../../../redux/slices/tables';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useState } from 'react';

export const Warning = () => {
  const dispatch = useDispatch();
  const [hovered, setHovered] = useState(false);
  const count = useAppSelector(
    state => state.vault.data.filter(r => !r.Optional && !r.Available).length,
  );
  if (count === 0) {
    return null;
  }
  const word = count === 1 ? 'is' : 'are';
  return (
    <Message
      variant="danger"
      style={{ margin: 15, cursor: 'pointer', textDecoration: hovered ? 'underline' : undefined }}
      onClick={() =>
        dispatch(SET_FILTER({ id: 'credentials', payload: 'optional:no available:no' }))
      }
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
    >
      There {word} {count} mandatory credential{count > 1 && 's'} that {word} not available!
    </Message>
  );
};
