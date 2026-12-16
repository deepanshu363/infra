import { Button } from 'react-bootstrap';
import { Dependencies } from '../../../redux/slices/build/types';
import { ReactNode, useState } from 'react';
import { SET_SELECTED_DEPENDENCIES } from '../../../redux/slices/build';
import { ShowIf } from '../../Utility/Show';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

type ToggleProps = {
  first?: true;
  children: ReactNode;
  name: keyof Dependencies;
  help: ReactNode;
};

export const Toggle = ({ children, name, first, help }: ToggleProps) => {
  const dispatch = useDispatch();
  const [hovered, setHovered] = useState(false);
  const selected = useAppSelector(state => state.build.dependencies.selected === name);
  const count = useAppSelector(state => state.build.dependencies.data[name].length);
  const corners = {
    borderTopRightRadius: 0,
    borderBottomRightRadius: 0,
    borderTopLeftRadius: first ? undefined : 0,
    borderBottomLeftRadius: first ? undefined : 0,
  };

  return (
    <div
      style={{
        marginLeft: -1,
        display: 'flex',
        flexGrow: 1,
        position: 'relative',
        zIndex: selected || hovered ? 1002 : 1001,
      }}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
    >
      <Button
        variant="secondary"
        disabled={selected || count === 0}
        style={{
          display: 'flex',
          margin: 0,
          width: '100%',
          ...corners,
        }}
        onClick={() => dispatch(SET_SELECTED_DEPENDENCIES(name))}
      >
        <span style={{ flexGrow: 1, textAlign: 'left' }}>{children}</span>{' '}
        <span
          style={{
            alignSelf: 'center',
            marginLeft: 3,
            paddingLeft: 5,
            paddingRight: 5,
            borderRadius: 50,
            fontSize: 11,
          }}
        >
          {count}
        </span>
      </Button>
      <ShowIf value={hovered}>{help}</ShowIf>
    </div>
  );
};
