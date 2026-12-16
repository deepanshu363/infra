import { MdClear } from 'react-icons/md';
import { SET_NAVIGATION_FILTER_TEXT } from '../../../redux/slices/navigation';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';

/**
 * Displays the filter input control
 * and the associated clear button
 */
export const Filter = () => {
  const dispatch = useDispatch();
  const filter = useAppSelector(state => state.navigation.filter);
  const width = useAppSelector(state => Math.max(50, state.navigation.width - 28));
  return (
    <div
      className="border border-gray"
      style={{
        marginLeft: -1,
        marginRight: -1,
        padding: '8px 7px 7px',
        width: 10000,
      }}
    >
      <div
        className="text-danger"
        style={{
          cursor: 'pointer',
          display: filter ? 'block' : 'none',
          padding: 7,
          position: 'absolute',
          left: width,
          top: 0,
          zIndex: 5,
        }}
        onClick={() => dispatch(SET_NAVIGATION_FILTER_TEXT(''))}
      >
        <MdClear style={{ verticalAlign: -3 }} />
      </div>
      <input
        className="has-italics-placeholder bg-body"
        type="text"
        placeholder="🔍 Filter&hellip;"
        value={filter}
        onChange={e => dispatch(SET_NAVIGATION_FILTER_TEXT(e.target.value))}
        style={{ border: 0, fontSize: 14, outline: 'none', width }}
      />
    </div>
  );
};
