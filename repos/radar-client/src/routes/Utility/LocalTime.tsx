import { memo } from 'react';
import { parseISO, format } from 'date-fns';

type LocalTimeProps = {
  // The timestamp as a string in the UTC time zone
  utc: string;
  // The optional output format. If more than one format
  // is specified, the component will be able to wrap between them
  formats?: string[];
};

/**
 * Renders a UTC time in the local time zone
 */
export const LocalTime = memo(({ utc, formats = ['yyyy/MM/dd HH:mm'] }: LocalTimeProps) => {
  if (!utc.endsWith('Z')) {
    // FIXME: The server should be returning the Z
    utc += 'Z';
  }
  const date = parseISO(utc);
  return formats
    .map(f => <span style={{ whiteSpace: 'nowrap' }}>{format(date, f)}</span>)
    .reduce((prev, next) => (
      <>
        {prev} {next}
      </>
    ));
});
