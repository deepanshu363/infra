import { BUILDS_TABLE_SET_FILTER } from '../../../../redux/slices/builds';
import { HIDE_MODAL } from '../../../../redux/slices/modals';
import { ReactNode, useState } from 'react';
import { shallowEqual, useDispatch } from 'react-redux';
import { useAppSelector } from '../../../../hooks/useSelector';

type ClickableFilter = {
  name: string;
  value: string;
};

type ClickableFilterExampleProps = {
  children: ReactNode;
  filters: ClickableFilter[];
};

export const ClickableFilterExample = ({ children, filters }: ClickableFilterExampleProps) => {
  const dispatch = useDispatch();
  const columns = useAppSelector(state => state.builds.columns, shallowEqual);
  const [hovered, setHovered] = useState(false);
  const filter = filters.reduce((prev, next) => {
    let name = columns.find(c => c.Name === next.name)?.ShortName || next.name;
    if (name) {
      name += ':';
    } else {
      name = '';
    }
    return `${prev} ${name}${next.value}`;
  }, '');
  return (
    <p
      className={hovered ? 'bg-secondary bg-opacity-25' : undefined}
      style={{
        cursor: 'pointer',
        padding: '5px 15px 5px 35px',
        margin: '0 -15px',
      }}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      onClick={() => {
        dispatch(BUILDS_TABLE_SET_FILTER(filter.trim()));
        dispatch(HIDE_MODAL());
      }}
    >
      {children}
      <span style={{ float: 'right' }}>
        <code>{filter}</code>
      </span>
      <span style={{ clear: 'both', display: 'block' }}></span>
    </p>
  );
};
