using System;
using System.Collections.Generic;
using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;
using Microsoft.EntityFrameworkCore;

namespace RadarBackend.Models.Entities;

[Table("EcmMasterRecord")]
public partial class EcmMasterRecord
{
    [Key]
    public int Id { get; set; }

    public int BomId { get; set; }

    public int EcmMockMasterRecordId { get; set; }

    [ForeignKey("BomId")]
    [InverseProperty("EcmMasterRecords")]
    public virtual Bom Bom { get; set; } = null!;
}
