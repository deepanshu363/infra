import { BiNetworkChart } from 'react-icons/bi';
import { Button } from 'react-bootstrap';
import { FaArrowCircleUp } from 'react-icons/fa';
import { ReactNode, useState } from 'react';
import { SET_SELECTED_DEPENDENCIES } from '../../../redux/slices/build';
import { ShowIf } from '../../Utility/Show';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

type GraphButtonProps = {
  help: ReactNode;
};

/**
 * Displays the button used to open the dependency graph modal dialog
 */
export const GraphButton = ({ help }: GraphButtonProps) => {
  const dispatch = useDispatch();
  const [hovered, setHovered] = useState(false);
  const selected = useAppSelector(state => state.build.dependencies.selected === 'Graph');
  return (
    <div
      style={{
        display: 'flex',
        flexGrow: 1,
        position: 'relative',
        zIndex: selected ? 1003 : hovered ? 1002 : 1001,
      }}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
    >
      <Button
        variant="primary"
        disabled={selected}
        style={{
          display: 'flex',
          flexGrow: 1,
          marginLeft: -1,
          borderTopLeftRadius: 0,
          borderBottomLeftRadius: 0,
          textAlign: 'left',
          width: '100%',
        }}
        onClick={() => dispatch(SET_SELECTED_DEPENDENCIES('Graph'))}
      >
        <span style={{ flexGrow: 1, textAlign: 'left' }}>
          <FaArrowCircleUp /> Graph
        </span>
        <span
          style={{
            alignSelf: 'center',
            marginLeft: 3,
            paddingLeft: 3,
            paddingRight: 3,
            borderRadius: 50,
            fontSize: 11,
          }}
        >
          <BiNetworkChart />
        </span>
      </Button>
      <ShowIf value={hovered}>{help}</ShowIf>
    </div>
  );
};
