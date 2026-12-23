package com.jarvis.app

import org.junit.Assert.assertEquals
import org.junit.Test

/** Hazri register: kaun-sa vaakya kis ustad ka. Koi patch kisi ka kaam chheene to build lal ho jaati hai. */
class JobDeskTest {
    private fun check(job: Job?, vararg lines: String) {
        for (s in lines) assertEquals(s, job, JobDesk.pick(s))
    }

    @Test fun reminderExpert() {
        check(
            Job.YAAD, "kal 5 baje office jaana hai yaad dilana", "main 9 baje market jaunga mujhe yad dila dena",
            "10 minute baad yaad dilao market jaana hai", "kal subah 7 baje wifi band karne ki yaad dilana"
        )
    }

    @Test fun todoExpert() {
        check(Job.TODO, "todo mein jodo volume kam karna", "mera todo dikhao")
    }

    @Test fun travelExpert() {
        check(Job.SAFAR, "bike se hyderabad jaana hai", "chennai se delhi train se jaana hai", "train se")
    }

    @Test fun infoExpert() {
        check(Job.JAANKARI, "ram kitni free hai", "storage kitni bachi hai")
    }

    @Test fun negationComesFirst() {
        check(Job.MANA, "torch band mat karo", "wifi on mat karo")
    }

    @Test fun managerStaysOutOfOthersWork() {
        check(
            null, "torch jalao", "wifi band karo", "volume kam karo", "youtube par gaana chalao",
            "udisa ka song play karo", "rahul ko call karo", "rahul ko message bhejo kal mumbai jaana hai",
            "yaad rakhna mera naam raj hai", "mera naam kya hai"
        )
    }
}
