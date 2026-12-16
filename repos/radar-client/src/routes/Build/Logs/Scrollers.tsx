import { FixedSizeList } from 'react-window';
import { Ref, useEffect } from 'react';
import { useAppSelector } from '../../../hooks/useSelector';

type ScrollerProps = {
  listRef: Ref<FixedSizeList>;
};

/**
 * This scroller listens for changes in the currently selected
 * query match and scrolls to the corresponding row position.
 *
 * @param props The component props
 * @param props.listRef The ref of the console log rows
 */
export const SearchScroller = ({ listRef }: ScrollerProps) => {
  const match = useAppSelector(state => state.logs.matches[state.logs.current - 1]);
  useEffect(() => {
    if (listRef && typeof listRef !== 'function' && listRef.current && match) {
      listRef.current.scrollToItem(match, 'center');
    }
  }, [match]);
  return null;
};

/**
 * This scroller listens for changes in the scroll offset
 * and keeps scrolling the console log while more logs are loaded.
 * This only happens only when the log is alkready scrolled to
 * the bottom of the screen. See also `autoScrollEpic.ts`.
 *
 * @param props The component props
 * @param props.listRef The ref of the console log rows
 */
export const AutoScroller = ({ listRef }: ScrollerProps) => {
  const offset = useAppSelector(state => state.logs.scroll.offset);
  useEffect(() => {
    if (listRef && typeof listRef !== 'function' && listRef.current && offset) {
      listRef.current.scrollTo(offset * 20);
    }
  }, [offset]);
  return null;
};
