using System.Text;
using Provisioner;
using Provisioner.Libraries;
using Provisioner.Models.Operations;
using Provisioner.Processors;

namespace ProvisionerTests
{
    // A sample model for the tests
    public class TestModel : WithTrace
    {
        public required string Value { get; set; }
    }
}
