import { arrayEqualByFunc } from '../../../utilities/comparators';
import { ListHeader } from './ListHeader';
import { ListItem } from './ListItem';
import { Message } from '../Message';
import { PayloadAction } from '@reduxjs/toolkit';
import { RootState } from '../../../redux/store';
import { ShowIf, ShowUnless } from '../../Utility/Show';
import { useAppSelector } from '../../../hooks/useSelector';

export type ListProps<T, V> = {
  what: string | [string, string];
  select: (item: T) => PayloadAction<T>;
  selector: (state: RootState) => T[];
  label: (item: T) => string;
  selected: (state: RootState) => V | undefined;
  value: (item: T) => V;
};

/**
 * A generic redux-driven list with a selectable value
 *
 * @param props The component props
 * @param props.what The name of the kind of items to be listed
 * @param props.select A callback that returns the redux action to dispatch when selecting an item
 * @param props.selected A redux selector that returns the selected value
 * @param props.selector A redux selector that returns all the available items
 * @param props.label A function to return the string value of a list item
 * @param props.value A function to return the string value of a list item
 */
export const List = <T, V>({ what, select, selector, label, selected, value }: ListProps<T, V>) => {
  const [singular, plural] = typeof what === 'string' ? [what, what + 's'] : what;
  const items = useAppSelector(
    selector,
    arrayEqualByFunc(v => label(v)),
  );
  return (
    <div style={{ display: 'flex', flexDirection: 'column' }}>
      <ShowUnless value={Boolean(items.length)}>
        <Message variant="info" style={{ margin: 20 }}>
          There are no {plural} to display.
        </Message>
      </ShowUnless>
      <ShowIf value={Boolean(items.length)}>
        <ListHeader>Please select a {singular}:</ListHeader>
        <ul style={{ padding: 0 }}>
          {items.map(item => (
            <ListItem
              key={label(item)}
              select={select}
              selected={selected}
              item={item}
              label={label(item)}
              value={value(item)}
            />
          ))}
        </ul>
      </ShowIf>
    </div>
  );
};
