using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("LDAPPropertiesMapping")]
public partial class LdappropertiesMapping
{
    [Key]
    public int Id { get; set; }

    [StringLength(30)]
    public string Name { get; set; } = null!;

    [StringLength(30)]
    public string Property { get; set; } = null!;

    [Column("LDAPConfigId")]
    public int LdapconfigId { get; set; }

    [ForeignKey("LdapconfigId")]
    [InverseProperty("LdappropertiesMappings")]
    public virtual Ldapconfig Ldapconfig { get; set; } = null!;
}
