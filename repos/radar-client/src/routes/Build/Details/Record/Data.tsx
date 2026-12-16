import { Cell } from '../../Common/Cell';
import { Grid } from '../../Common/Grid';
import { help } from './help';
import { Link } from '../../Common/Link';
import { LongValue } from '../../Common/LongValue';
import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../../../hooks/useSelector';

export const Data = () => {
  const data = useAppSelector(state => state.build.record.data, shallowEqual);
  return (
    <Grid>
      <Cell title="Build system" help={help.system}>
        {data.BuildSystem}
      </Cell>
      <Cell title="Build number" help="The build number increments for every execution of the job">
        {data.BuildNumber}
      </Cell>
      <Cell
        title="Package number"
        help="The package number increments for every packaging or re-packaging of a build"
      >
        {data.PackageNumber}
      </Cell>
      <Cell title="Build type" help={help.buildType}>
        {data.Type}
      </Cell>
      <Cell title="Package type" help={help.packageType}>
        {data.PackageType}
      </Cell>
      <Cell
        title="Created by"
        help="Username of the person or service account that kicked off the build, if available."
      >
        {data.UserInfo}
      </Cell>
      <Cell
        title="Build URL"
        help="The link to the system where this build was executed, if available."
      >
        <Link href={data.BuildURL} />
      </Cell>
      <Cell title="Build record id" help="The unique identifier for this build in Orbit">
        {data.BuildRecordID}
      </Cell>
      <Cell title="Pipeline version" help={help.pipelineCommon}>
        {data.BuildSystemVersion}
      </Cell>
      <Cell title="Whitelisting status" help={help.whitelisting}>
        {data.WhitelistingStatus ?? 'N/A'}
      </Cell>
      <Cell title="Comment" help={help.comment}>
        <LongValue title="Kick off comment" size={20}>
          {data.KickOffComment}
        </LongValue>
      </Cell>
      <Cell title="Note" help="The note may contain an error message">
        <LongValue title="Build note" size={20}>
          {data.BuildComment}
        </LongValue>
      </Cell>
    </Grid>
  );
};
