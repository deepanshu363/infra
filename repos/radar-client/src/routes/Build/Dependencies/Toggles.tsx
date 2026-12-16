import { FaArrowCircleDown, FaArrowCircleUp } from 'react-icons/fa';
import { GraphButton } from './GraphButton';
import { Help } from './Help';
import { Toggle } from './Toggle';

export const Toggles = () => (
  <div style={{ display: 'flex', margin: 15, marginBottom: 0 }}>
    <Toggle
      name="UpstreamOrbitDependencies"
      first
      help={<Help>Orbit builds consumed by this build</Help>}
    >
      <FaArrowCircleUp /> Upstream
    </Toggle>
    <Toggle name="OrbitDependencies" help={<Help>Orbit builds that consumed this build</Help>}>
      <FaArrowCircleDown /> Downstream
    </Toggle>
    <Toggle name="ArtifactoryDependencies" help={<Help>Artifacts consumed by this build</Help>}>
      <FaArrowCircleUp /> Artifactory
    </Toggle>
    <Toggle
      name="EcmDependencies"
      help={<Help style={{ right: 0 }}>eCM builds consumed by this build</Help>}
    >
      <FaArrowCircleUp /> Ecm
    </Toggle>
    <Toggle
      name="GitCheckouts"
      help={<Help style={{ right: 0 }}>GIT checkouts performed by this build</Help>}
    >
      <FaArrowCircleUp /> Git
    </Toggle>
    <GraphButton
      help={
        <Help style={{ right: 0 }}>
          The network graph displays only:
          <ul>
            <li>upstream Orbit builds and packages</li>
            <li>upstream eCM builds and packages</li>
          </ul>
          <p>For eCM builds and packages only the immediate dependencies are shown.</p>
          <p>
            For Orbit builds and packages the recursion depth can be increased up to <code>10</code>
            .
          </p>
          <p style={{ margin: 0 }}>Graph nodes are clickable.</p>
        </Help>
      }
    />
  </div>
);
