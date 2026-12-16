import AutoSizer from 'react-virtualized-auto-sizer';
import { AutoScroller, SearchScroller } from './Scrollers';
import { FETCH_LOGS, RESET_LOGS, SET_SCROLL_BOTTOM } from '../../../redux/slices/logs';
import { FixedSizeList } from 'react-window';
import { Mono } from '../../Utility/Mono';
import { Ref, createRef, useEffect } from 'react';
import { RowWithSpinner } from './RowWithSpinner';
import { Search } from './Search/Search';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WithDelay } from '../../Utility/WithDelay';
import { WithLoadingLogs } from './WithLoadingLogs';

/**
 * Top level component for displaying the console log for a build
 */
export const Logs = () => {
  const dispatch = useDispatch();
  const id = useAppSelector(state => state.build.report.data.BuildRecordID);
  useEffect(() => {
    if (id) {
      dispatch(FETCH_LOGS());
    }
    return () => {
      dispatch(RESET_LOGS());
    };
  }, [dispatch, id]);
  const count = useAppSelector(state => state.logs.lines.length + 1);
  const ref: Ref<FixedSizeList> = createRef();
  return (
    <WithDelay>
      <WithLoadingLogs>
        <Search />
        <AutoScroller listRef={ref} />
        <SearchScroller listRef={ref} />
        <Mono style={{ flexGrow: 1, minHeight: 200, fontSize: 12, whiteSpace: 'nowrap' }}>
          <AutoSizer
            onScroll={event => {
              const target = event.target as HTMLDivElement;
              dispatch(
                SET_SCROLL_BOTTOM(
                  target.scrollHeight - target.scrollTop <= target.clientHeight + 15,
                ),
              );
            }}
          >
            {({ height, width }) => {
              if (!height || !width) {
                return <></>;
              }
              return (
                <FixedSizeList
                  ref={ref}
                  height={height}
                  itemCount={count}
                  itemSize={18}
                  style={{ overflow: 'scroll', paddingLeft: 15, paddingRight: 15 }}
                  width={width}
                >
                  {RowWithSpinner}
                </FixedSizeList>
              );
            }}
          </AutoSizer>
        </Mono>
      </WithLoadingLogs>
    </WithDelay>
  );
};
