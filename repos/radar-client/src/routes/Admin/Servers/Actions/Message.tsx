import lowerCase from 'lodash/lowerCase';
import { arrayEqualByProp } from '../../../../utilities/comparators';
import { useAppSelector } from '../../../../hooks/useSelector';

type MessageProps = {
  action: string;
};

export const Message = ({ action }: MessageProps) => {
  const selected = useAppSelector(
    state => state.servers.selectedServers,
    arrayEqualByProp('ProductId'),
  );
  if (selected.length > 1) {
    return (
      <div>
        You are about to <em>{lowerCase(action)}</em> the current instances for:
        <ul>
          {selected.map(s => (
            <li key={s.ProductId}>
              <code>{s.ProductLongName}</code>
            </li>
          ))}
        </ul>
        <p>You cannot undo this.</p>
      </div>
    );
  }
  return (
    <div>
      <p>
        You are about to <em>{lowerCase(action)}</em> the current instance for{' '}
        <code>{selected[0].ProductLongName}</code>.
      </p>
      <p>You cannot undo this.</p>
    </div>
  );
};
