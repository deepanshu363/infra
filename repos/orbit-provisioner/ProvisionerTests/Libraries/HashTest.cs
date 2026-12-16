using Provisioner.Libraries.impl;

namespace ProvisionerTests.Security
{
    public class SecurityTest
    {
        [Test]
        public void TestSha256()
        {
            string input = "test";
            string expected = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";
            string actual = new Hash().Sha256(input);
            Assert.AreEqual(expected, actual);
        }
    }
}
