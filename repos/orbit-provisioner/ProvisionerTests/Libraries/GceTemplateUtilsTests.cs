using Google.Cloud.Compute.V1;
using Provisioner.Libraries;
using Provisioner.Libraries.Gce.impl;

namespace ProvisionerTests.Libraries
{
    public class GceTemplateUtilsTests
    {
        private InstanceTemplate CreateGcpTemplate(
            string name,
            string? version = null,
            bool isDeprecated = false
        )
        {
            var template = new InstanceTemplate { Properties = new InstanceProperties() };
            template.Properties.Labels.Add("name", name);
            if (version != null)
            {
                template.Properties.Labels.Add("version", version);
            }
            if (isDeprecated)
            {
                template.Properties.Labels.Add("deprecated", "true");
            }
            return template;
        }

        [Test]
        public void ParseTemplates_GroupsByNameAndSortsBySemverDescending()
        {
            var templates = new List<InstanceTemplate>
            {
                // Orbit group
                CreateGcpTemplate("orbit-jenkins", "1-2-0"),
                CreateGcpTemplate("orbit-jenkins", "1-10-0"), // Should be higher than 1.2.0
                CreateGcpTemplate("orbit-jenkins", "2-0-0"),
                // Other group
                CreateGcpTemplate("other-jenkins", "1-0-0"),
                CreateGcpTemplate("other-jenkins", "2-3-4"),
                CreateGcpTemplate("other-jenkins", "1-20-0"),
            };
            var mocker = new AutoSubstitute();
            mocker.GetSubstituteFor<ISettings>().OrbitEnvironment.Returns("prod");
            var service = mocker.CreateInstance<GceTemplateUtils>();
            var results = service.ParseTemplates(templates);
            Assert.AreEqual(2, results.Count());
            Assert.AreEqual("orbit-jenkins", results.First().Name);
            CollectionAssert.AreEqual(
                new[] { "2.0.0", "1.10.0", "1.2.0" },
                results.First().Released
            );
            Assert.AreEqual("other-jenkins", results.Last().Name);
            CollectionAssert.AreEqual(
                new[] { "2.3.4", "1.20.0", "1.0.0" },
                results.Last().Released
            );
        }

        [Test]
        public void ParseTemplates_HandlesMissingLabels()
        {
            var templates = new List<InstanceTemplate>
            {
                new InstanceTemplate { Properties = new InstanceProperties() }, // no labels
                new InstanceTemplate
                {
                    Properties = new InstanceProperties { Labels = { { "version", "1-1-0" } } },
                }, // no name
                CreateGcpTemplate("orbit-jenkins", "1-0-0"),
            };
            var mocker = new AutoSubstitute();
            mocker.GetSubstituteFor<ISettings>().OrbitEnvironment.Returns("prod");
            var service = mocker.CreateInstance<GceTemplateUtils>();
            var results = service.ParseTemplates(templates);
            Assert.AreEqual(1, results.Count());
            Assert.AreEqual("1.0.0", results.First().Released.First());
        }

        [Test]
        public void ParseTemplates_DevPopulatesSnapshots()
        {
            var templates = new List<InstanceTemplate>
            {
                CreateGcpTemplate("orbit-jenkins", "1-0-0"),
            };
            var mocker = new AutoSubstitute();
            mocker.GetSubstituteFor<ISettings>().OrbitEnvironment.Returns("dev");
            var service = mocker.CreateInstance<GceTemplateUtils>();
            var results = service.ParseTemplates(templates);
            Assert.AreEqual(1, results.Count());
            Assert.IsEmpty(results.First().Released);
            Assert.Contains("1.0.0", results.First().Snapshots.ToList());
        }

        [Test]
        public void ParseTemplates_InvalidVersion()
        {
            var mocker = new AutoSubstitute();
            var templates = new List<InstanceTemplate>
            {
                CreateGcpTemplate("orbit-jenkins", "1.9.9"),
                CreateGcpTemplate("orbit-jenkins", "2.invalid.5"), // Resolves to 2.0.5.0.0
                CreateGcpTemplate("orbit-jenkins", "2.1.0"),
            };
            mocker.GetSubstituteFor<ISettings>().OrbitEnvironment.Returns("prod");
            var service = mocker.CreateInstance<GceTemplateUtils>();
            var results = service.ParseTemplates(templates);
            var expectedOrder = new[] { "2.1.0", "2.invalid.5", "1.9.9" };
            CollectionAssert.AreEqual(expectedOrder, results.First().Released);
        }
    }
}
