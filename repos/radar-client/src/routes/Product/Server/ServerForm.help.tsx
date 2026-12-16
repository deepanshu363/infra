export const help = {
  manage: (
    <div>
      <p>
        <strong>Manage the server for your product</strong>
      </p>
      <p>
        Select the required template name and version, as well as the VM size and click{' '}
        <code>Submit</code> to provision a new server or re-provision an existing server for your
        product.
      </p>
    </div>
  ),
  templateName: (
    <div>
      <p>
        <strong>Template Name</strong>
      </p>
      <p>The VM template used by the server.</p>
      <p>
        To change a product's template, select a template from the list of available templates in
        the dropdown.
      </p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  templateVersion: (
    <div>
      <p>
        <strong>Template Version</strong>
      </p>
      <p>The VM template version used by the server.</p>
      <p>
        To change a product's template version, select a version from the list of available template
        versions in the dropdown.
      </p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
  vmSize: (
    <div>
      <p>
        <strong>VM Size</strong>
      </p>
      <p>The VM size of product's server</p>
      <p>
        To change a product's VM size, select a size from the list of available VM sizes in the
        dropdown.
      </p>
      <p>
        Note that each product is assigned a maximum allowed VM size. No size options larger than
        the maximum allowed will be available.
      </p>
      <p>
        <em>Mandatory field</em>
      </p>
    </div>
  ),
};
